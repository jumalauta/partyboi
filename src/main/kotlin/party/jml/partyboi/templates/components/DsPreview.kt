package party.jml.partyboi.templates.components

import kotlinx.html.FlowContent
import kotlinx.html.a
import kotlinx.html.img
import party.jml.partyboi.entries.Preview
import party.jml.partyboi.templates.dsIcon

/**
 * An entry's preview (the design system's Preview): a link to the full picture, video or sound, which the
 * design system's script opens in a viewer over the page. Without the script the link opens the file.
 * [name] is the entry's name, for the picture's alt and the viewer's name. [large] fills its column.
 */
fun FlowContent.dsPreview(preview: Preview, name: String, large: Boolean = false) {
    val sound = preview.previewAudioFilePath != null
    val video = !sound && preview.previewFileIsVideo
    a(href = if (sound) preview.externalPreviewAudioFileUrl() else preview.externalPreviewFileUrl(), classes = if (large) "large" else null) {
        attributes["data-ds-preview"] = when {
            sound -> "audio"
            video -> "video"
            else -> ""
        }
        if (sound) attributes["data-ds-cover"] = preview.externalPreviewFileUrl()
        attributes["data-user-text"] = "" // the picture's alt holds the entry's name
        img(src = preview.externalUrl(), alt = if (sound || video) "Play $name" else "Preview of $name") {
            attributes["loading"] = "lazy"
        }
        if (sound || video) dsIcon("player-play")
    }
}
