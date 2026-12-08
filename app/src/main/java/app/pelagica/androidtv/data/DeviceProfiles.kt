package app.pelagica.androidtv.data

import android.media.MediaCodecInfo.CodecProfileLevel
import android.media.MediaCodecList
import android.media.MediaFormat
import org.jellyfin.sdk.model.api.CodecProfile
import org.jellyfin.sdk.model.api.CodecType
import org.jellyfin.sdk.model.api.DeviceProfile
import org.jellyfin.sdk.model.api.DirectPlayProfile
import org.jellyfin.sdk.model.api.DlnaProfileType
import org.jellyfin.sdk.model.api.EncodingContext
import org.jellyfin.sdk.model.api.MediaStreamProtocol
import org.jellyfin.sdk.model.api.ProfileCondition
import org.jellyfin.sdk.model.api.ProfileConditionType
import org.jellyfin.sdk.model.api.ProfileConditionValue
import org.jellyfin.sdk.model.api.SubtitleDeliveryMethod
import org.jellyfin.sdk.model.api.SubtitleProfile
import org.jellyfin.sdk.model.api.TranscodingProfile

internal object DeviceProfiles {
    private const val MAX_BITRATE = 120_000_000

    // The FFmpeg extension decodes these in software when the device has no decoder.
    private val AUDIO_CODECS = listOf(
        "aac", "mp3", "mp2", "ac3", "eac3", "dts", "truehd", "mlp",
        "flac", "alac", "opus", "vorbis", "pcm_s16le", "pcm_s24le",
    )

    private val SUBTITLE_EMBED = listOf("srt", "subrip", "ass", "ssa", "vtt", "webvtt", "pgssub", "dvdsub", "dvbsub", "mov_text", "ttml")
    private val SUBTITLE_EXTERNAL = listOf("srt", "subrip", "ass", "ssa", "vtt", "webvtt", "ttml")

    private class VideoCodec(val name: String, val mime: String, val tenBitProfiles: Set<Int>)

    private val VIDEO_CODECS = listOf(
        VideoCodec("h264", MediaFormat.MIMETYPE_VIDEO_AVC, setOf(CodecProfileLevel.AVCProfileHigh10)),
        VideoCodec(
            "hevc",
            MediaFormat.MIMETYPE_VIDEO_HEVC,
            setOf(CodecProfileLevel.HEVCProfileMain10, CodecProfileLevel.HEVCProfileMain10HDR10),
        ),
        VideoCodec("vp9", MediaFormat.MIMETYPE_VIDEO_VP9, setOf(CodecProfileLevel.VP9Profile2, CodecProfileLevel.VP9Profile2HDR)),
        // Literal values: the AV1 constants were added in API 29.
        VideoCodec("av1", "video/av01", setOf(0x2)),
        VideoCodec("vp8", MediaFormat.MIMETYPE_VIDEO_VP8, emptySet()),
        VideoCodec("mpeg2video", MediaFormat.MIMETYPE_VIDEO_MPEG2, emptySet()),
        VideoCodec("mpeg4", MediaFormat.MIMETYPE_VIDEO_MPEG4, emptySet()),
    )

    val profile: DeviceProfile by lazy { build() }

    private fun build(): DeviceProfile {
        val decoders = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.filterNot { it.isEncoder }
        fun decodersFor(mime: String) = decoders.filter { info -> info.supportedTypes.any { it.equals(mime, true) } }

        val supported = VIDEO_CODECS.filter { decodersFor(it.mime).isNotEmpty() }
        val eightBitOnly = supported.filter { codec ->
            decodersFor(codec.mime).none { info ->
                info.getCapabilitiesForType(codec.mime).profileLevels.any { it.profile in codec.tenBitProfiles }
            }
        }
        val videoCodecs = supported.map { it.name }
        val audio = AUDIO_CODECS.joinToString(",")

        fun video(container: String, codecs: List<String> = videoCodecs, audioCodecs: String = audio) =
            DirectPlayProfile(
                container = container,
                videoCodec = codecs.joinToString(","),
                audioCodec = audioCodecs,
                type = DlnaProfileType.VIDEO,
            )

        val transcodeVideo = listOf("hevc", "h264").filter { it in videoCodecs }.ifEmpty { listOf("h264") }

        return DeviceProfile(
            name = "Pelagica ExoPlayer",
            maxStreamingBitrate = MAX_BITRATE,
            maxStaticBitrate = MAX_BITRATE,
            directPlayProfiles = listOf(
                video("mp4,m4v,mov"),
                video("mkv"),
                video("ts,mpegts,m2ts"),
                video("webm", videoCodecs.filter { it in setOf("vp8", "vp9", "av1") }, "opus,vorbis"),
                video("avi"),
            ),
            transcodingProfiles = listOf(
                TranscodingProfile(
                    container = "ts",
                    type = DlnaProfileType.VIDEO,
                    videoCodec = transcodeVideo.joinToString(","),
                    audioCodec = "aac,ac3,eac3,mp3",
                    protocol = MediaStreamProtocol.HLS,
                    context = EncodingContext.STREAMING,
                    minSegments = 1,
                    breakOnNonKeyFrames = true,
                    conditions = emptyList(),
                ),
            ),
            containerProfiles = emptyList(),
            codecProfiles = eightBitOnly.map { codec ->
                CodecProfile(
                    type = CodecType.VIDEO,
                    codec = codec.name,
                    conditions = listOf(
                        ProfileCondition(
                            condition = ProfileConditionType.LESS_THAN_EQUAL,
                            property = ProfileConditionValue.VIDEO_BIT_DEPTH,
                            value = "8",
                            isRequired = false,
                        ),
                    ),
                    applyConditions = emptyList(),
                )
            },
            subtitleProfiles = SUBTITLE_EMBED.map { SubtitleProfile(format = it, method = SubtitleDeliveryMethod.EMBED) } +
                SUBTITLE_EXTERNAL.map { SubtitleProfile(format = it, method = SubtitleDeliveryMethod.EXTERNAL) },
        )
    }
}
