package br.com.godest.core.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.getOfflineTtsConfig
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream

enum class VoiceGuideState {
    NOT_PREPARED,
    DOWNLOADING,
    PREPARING,
    READY,
    UNAVAILABLE,
}

/**
 * Orientação por voz com Piper (voz pt_BR Faber Medium) via sherpa-onnx.
 *
 * O modelo (~65 MB) não vai dentro do APK: é baixado do release oficial do
 * sherpa-onnx na primeira navegação e guardado no armazenamento interno.
 * Se o download ou a inicialização falhar, a navegação continua apenas com
 * as instruções escritas na tela.
 */
class PiperVoiceGuide(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val voiceDirectory =
        File(appContext.filesDir, "piper/$MODEL_DIRECTORY_NAME")

    @Volatile
    private var tts: OfflineTts? = null

    @Volatile
    private var preparing = false

    /**
     * Baixa o modelo se necessário e inicializa o motor. Executa uma vez por
     * chamada concorrente; chamadas seguintes retornam o estado atual.
     */
    suspend fun prepare(): VoiceGuideState {
        if (tts != null) return VoiceGuideState.READY
        if (preparing) return VoiceGuideState.DOWNLOADING
        preparing = true
        return try {
            withContext(Dispatchers.IO) {
                if (!isModelDownloaded()) {
                    downloadModel()
                }
                initializeTts()
            }
            if (tts != null) VoiceGuideState.READY else VoiceGuideState.UNAVAILABLE
        } catch (error: Exception) {
            tts = null
            VoiceGuideState.UNAVAILABLE
        } finally {
            preparing = false
        }
    }

    fun speak(text: String) {
        scope.launch {
            val engine = tts ?: return@launch
            val audio = runCatching { engine.generate(text.trim()) }.getOrNull() ?: return@launch
            play(audio.samples, audio.sampleRate)
        }
    }

    fun release() {
        tts?.free()
        tts = null
    }

    /** Verdadeiro quando o modelo já foi baixado e extraído uma única vez. */
    fun isModelDownloaded(): Boolean =
        File(voiceDirectory, MODEL_FILE_NAME).isFile &&
            File(voiceDirectory, TOKENS_FILE_NAME).isFile &&
            File(voiceDirectory, ESPEAK_DATA_DIRECTORY).isDirectory

    private fun downloadModel() {
        val archive = File(appContext.cacheDir, ARCHIVE_FILE_NAME)
        val connection = (URL(MODEL_ARCHIVE_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("User-Agent", USER_AGENT)
        }
        try {
            if (connection.responseCode !in 200..299) {
                throw IllegalStateException("Download da voz respondeu HTTP ${connection.responseCode}")
            }
            connection.inputStream.use { input ->
                archive.outputStream().use { output -> input.copyTo(output) }
            }
        } finally {
            connection.disconnect()
        }
        extractArchive(archive)
        archive.delete()
    }

    private fun extractArchive(archive: File) {
        val targetRoot = File(appContext.filesDir, "piper").apply { mkdirs() }
        archive.inputStream().buffered().use { fileInput ->
            BZip2CompressorInputStream(fileInput).use { bzipInput ->
                TarArchiveInputStream(bzipInput).use { tarInput ->
                    var entry = tarInput.nextEntry
                    while (entry != null) {
                        val outputFile = File(targetRoot, entry.name)
                        val canonicalTarget = outputFile.canonicalPath
                        if (!canonicalTarget.startsWith(targetRoot.canonicalPath + File.separator)) {
                            throw IllegalStateException("Entrada inválida no arquivo da voz: ${entry.name}")
                        }
                        if (entry.isDirectory) {
                            outputFile.mkdirs()
                        } else {
                            outputFile.parentFile?.mkdirs()
                            outputFile.outputStream().use { output ->
                                tarInput.copyTo(output)
                            }
                        }
                        entry = tarInput.nextEntry
                    }
                }
            }
        }
    }

    private fun initializeTts() {
        val config = getOfflineTtsConfig(
            modelDir = voiceDirectory.absolutePath,
            modelName = MODEL_FILE_NAME,
            acousticModelName = "",
            vocoder = "",
            voices = "",
            lexicon = "",
            dataDir = File(voiceDirectory, ESPEAK_DATA_DIRECTORY).absolutePath,
            dictDir = "",
            ruleFsts = "",
            ruleFars = "",
            numThreads = 4,
        )
        tts = OfflineTts(assetManager = null, config = config)
    }

    private fun play(samples: FloatArray, sampleRate: Int) {
        if (samples.isEmpty() || sampleRate <= 0) return
        val shorts = ShortArray(samples.size) { index ->
            (samples[index].coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()
        }
        val minBufferBytes = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        val bufferBytes = maxOf(minBufferBytes, shorts.size * 2)
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setBufferSizeInBytes(bufferBytes)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        try {
            track.write(shorts, 0, shorts.size)
            track.play()
            // MODE_STATIC: a escrita já copiou os samples; basta esperar tocar.
            val durationMs = (samples.size * 1000L / sampleRate) + 500L
            Thread.sleep(durationMs)
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        } finally {
            runCatching {
                track.stop()
                track.release()
            }
        }
    }

    private companion object {
        const val MODEL_DIRECTORY_NAME = "vits-piper-pt_BR-faber-medium"
        const val MODEL_FILE_NAME = "pt_BR-faber-medium.onnx"
        const val TOKENS_FILE_NAME = "tokens.txt"
        const val ESPEAK_DATA_DIRECTORY = "espeak-ng-data"
        const val ARCHIVE_FILE_NAME = "pt_BR-faber-medium.tar.bz2"
        const val MODEL_ARCHIVE_URL =
            "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/vits-piper-pt_BR-faber-medium.tar.bz2"
        const val USER_AGENT = "GoDest/1.0 (Android; arthurg.santos@proton.me)"
        const val CONNECT_TIMEOUT_MS = 30_000
        const val READ_TIMEOUT_MS = 120_000
    }
}
