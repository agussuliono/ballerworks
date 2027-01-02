package id.ballerworks.coredesignsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Solid Precision R2, 24-unit vectors. Opaque single-color glyphs with
 * true even-odd cutouts; backgrounds show through without a painted hole.
 * Round optical corners, consistent negative space, and paired mirrors.
 * Chevron, launcher, and splash remain their independent existing assets. */
internal data class FacetPart(val data:String,val rotation:Float=0f,
 val mirror:Boolean=false,val evenOdd:Boolean=false,val strokeWidth:Float=0f,
 val opacity:Float=1f)
internal val facetGlyphs:Map<String,List<FacetPart>> = mapOf(
 "photo" to listOf(
  FacetPart("M6.4 3.8h11.2A3.6 3.6 0 0 1 21.2 7.4v9.2a3.6 3.6 0 0 1-3.6 3.6H6.4a3.6 3.6 0 0 1-3.6-3.6V7.4a3.6 3.6 0 0 1 3.6-3.6ZM5.1 16.4l4.2-4.1a1.3 1.3 0 0 1 1.8 0l2.6 2.8 1.5-1.6a1.3 1.3 0 0 1 1.8 0l1.9 2.2v.8a1.1 1.1 0 0 1-1.1 1.1H6.2a1.1 1.1 0 0 1-1.1-1.1ZM16 6.6a1.9 1.9 0 1 0 0 3.8 1.9 1.9 0 1 0 0-3.8Z",rotation=0f,mirror=false,evenOdd=true,strokeWidth=0f)),
 "pola" to listOf(
  FacetPart("M5.8 3.7H8.9A2.1 2.1 0 0 1 11 5.8V18.2A2.1 2.1 0 0 1 8.9 20.3H5.8A2.1 2.1 0 0 1 3.7 18.2V5.8A2.1 2.1 0 0 1 5.8 3.7Z",rotation=0f,mirror=false,evenOdd=false,strokeWidth=0f),
  FacetPart("M15.2 3.7H18.3A2 2 0 0 1 20.3 5.7V8.9A2 2 0 0 1 18.3 10.9H15.2A2 2 0 0 1 13.2 8.9V5.7A2 2 0 0 1 15.2 3.7Z",rotation=0f,mirror=false,evenOdd=false,strokeWidth=0f),
  FacetPart("M15.2 13.1H18.3A2 2 0 0 1 20.3 15.1V18.3A2 2 0 0 1 18.3 20.3H15.2A2 2 0 0 1 13.2 18.3V15.1A2 2 0 0 1 15.2 13.1Z",rotation=0f,mirror=false,evenOdd=false,strokeWidth=0f)),
 "spacing" to listOf(
  FacetPart("M4.4 4.4H4.4A1.2 1.2 0 0 1 5.6 5.6V18.4A1.2 1.2 0 0 1 4.4 19.6H4.4A1.2 1.2 0 0 1 3.2 18.4V5.6A1.2 1.2 0 0 1 4.4 4.4Z",rotation=0f,mirror=false,evenOdd=false,strokeWidth=0f),
  FacetPart("M19.6 4.4H19.6A1.2 1.2 0 0 1 20.8 5.6V18.4A1.2 1.2 0 0 1 19.6 19.6H19.6A1.2 1.2 0 0 1 18.4 18.4V5.6A1.2 1.2 0 0 1 19.6 4.4Z",rotation=0f,mirror=false,evenOdd=false,strokeWidth=0f),
  FacetPart("M7.2 12h9.6M10.1 9.1 7.2 12l2.9 2.9m3.8-5.8 2.9 2.9-2.9 2.9",rotation=0f,mirror=false,evenOdd=false,strokeWidth=1.85f)),
 "corner" to listOf(
  FacetPart("M5.5 18.8V12.4A6.9 6.9 0 0 1 12.4 5.5h6.4",rotation=0f,mirror=false,evenOdd=false,strokeWidth=3.1f),
  FacetPart("M11.7 18.8v-5.4a1.7 1.7 0 0 1 1.7-1.7h5.4",rotation=0f,mirror=false,evenOdd=false,strokeWidth=2.5f)),
 "text" to listOf(
  FacetPart("M5.5 4.8h13a1.4 1.4 0 1 1 0 2.8h-5v10.2a1.5 1.5 0 0 1-3 0V7.6h-5a1.4 1.4 0 1 1 0-2.8Z",rotation=0f,mirror=false,evenOdd=true,strokeWidth=0f)),
 "replace" to listOf(
  FacetPart("M4 7h11V3.9l5.6 4.6L15 13V9.9H4a1.45 1.45 0 0 1 0-2.9Zm16 10H9v3.1l-5.6-4.6L9 11v3.1h11a1.45 1.45 0 0 1 0 2.9Z",rotation=0f,mirror=false,evenOdd=true,strokeWidth=0f)),
 "plus" to listOf(
  FacetPart("M10.6 5.7a1.4 1.4 0 0 1 2.8 0v4.9h4.9a1.4 1.4 0 0 1 0 2.8h-4.9v4.9a1.4 1.4 0 0 1-2.8 0v-4.9H5.7a1.4 1.4 0 0 1 0-2.8h4.9Z",rotation=0f,mirror=false,evenOdd=true,strokeWidth=0f)),
 "trash" to listOf(
  FacetPart("M6.3 8.3h11.4l-.7 10.1a2.4 2.4 0 0 1-2.4 2.1H9.4A2.4 2.4 0 0 1 7 18.4ZM9.8 10.6a.8.8 0 0 0-.8.8v5.3a.8.8 0 0 0 1.6 0v-5.3a.8.8 0 0 0-.8-.8Zm4.4 0a.8.8 0 0 0-.8.8v5.3a.8.8 0 0 0 1.6 0v-5.3a.8.8 0 0 0-.8-.8Z",rotation=0f,mirror=false,evenOdd=true,strokeWidth=0f),
  FacetPart("M5.25 5.6H18.75A0.95 0.95 0 0 1 19.7 6.55V6.55A0.95 0.95 0 0 1 18.75 7.5H5.25A0.95 0.95 0 0 1 4.3 6.55V6.55A0.95 0.95 0 0 1 5.25 5.6Z",rotation=0f,mirror=false,evenOdd=false,strokeWidth=0f),
  FacetPart("M10.45 3.5H13.55A1.15 1.15 0 0 1 14.7 4.65V4.85A1.15 1.15 0 0 1 13.55 6H10.45A1.15 1.15 0 0 1 9.3 4.85V4.65A1.15 1.15 0 0 1 10.45 3.5Z",rotation=0f,mirror=false,evenOdd=false,strokeWidth=0f)),
 "left" to listOf(
  FacetPart("M6.4 17.7A8 8 0 1 0 6.3 6.3",rotation=0f,mirror=false,evenOdd=false,strokeWidth=2.45f),
  FacetPart("M5.2 4.9q.2-.5.6-.1l3 3q.4.4-.1.6l-4.8 1.7q-.6.2-.4-.4Z",rotation=0f,mirror=false,evenOdd=true,strokeWidth=0f),
  FacetPart("M10.65 9.3H13.35A1.35 1.35 0 0 1 14.7 10.65V13.35A1.35 1.35 0 0 1 13.35 14.7H10.65A1.35 1.35 0 0 1 9.3 13.35V10.65A1.35 1.35 0 0 1 10.65 9.3Z",rotation=0f,mirror=false,evenOdd=false,strokeWidth=0f)),
 "right" to listOf(
  FacetPart("M6.4 17.7A8 8 0 1 0 6.3 6.3",rotation=0f,mirror=true,evenOdd=false,strokeWidth=2.45f),
  FacetPart("M5.2 4.9q.2-.5.6-.1l3 3q.4.4-.1.6l-4.8 1.7q-.6.2-.4-.4Z",rotation=0f,mirror=true,evenOdd=true,strokeWidth=0f),
  FacetPart("M10.65 9.3H13.35A1.35 1.35 0 0 1 14.7 10.65V13.35A1.35 1.35 0 0 1 13.35 14.7H10.65A1.35 1.35 0 0 1 9.3 13.35V10.65A1.35 1.35 0 0 1 10.65 9.3Z",rotation=0f,mirror=true,evenOdd=false,strokeWidth=0f)),
 "flipH" to listOf(
  FacetPart("M12 4H12A0.8 0.8 0 0 1 12.8 4.8V19.2A0.8 0.8 0 0 1 12 20H12A0.8 0.8 0 0 1 11.2 19.2V4.8A0.8 0.8 0 0 1 12 4Z",rotation=0f,mirror=false,evenOdd=false,strokeWidth=0f),
  FacetPart("M3.5 6.3Q3.5 5.2 4.2 6l4.3 5.4q.46.6 0 1.2L4.2 18Q3.5 18.8 3.5 17.7Z M20.5 6.3Q20.5 5.2 19.8 6l-4.3 5.4q-.46.6 0 1.2l4.3 5.4q.7.8.7-.3Z",rotation=0f,mirror=false,evenOdd=true,strokeWidth=0f)),
 "flipV" to listOf(
  FacetPart("M12 4H12A0.8 0.8 0 0 1 12.8 4.8V19.2A0.8 0.8 0 0 1 12 20H12A0.8 0.8 0 0 1 11.2 19.2V4.8A0.8 0.8 0 0 1 12 4Z",rotation=90f,mirror=false,evenOdd=false,strokeWidth=0f),
  FacetPart("M3.5 6.3Q3.5 5.2 4.2 6l4.3 5.4q.46.6 0 1.2L4.2 18Q3.5 18.8 3.5 17.7Z M20.5 6.3Q20.5 5.2 19.8 6l-4.3 5.4q-.46.6 0 1.2l4.3 5.4q.7.8.7-.3Z",rotation=90f,mirror=false,evenOdd=true,strokeWidth=0f)),
 "reset" to listOf(
  FacetPart("M4.35 10.5A7.8 7.8 0 1 1 6.8 17.8",rotation=0f,mirror=false,evenOdd=false,strokeWidth=2.4f),
  FacetPart("M2.25 8.2q-.45 0-.2.45l2.2 4.1q.25.45.5 0l2.2-4.1q.25-.45-.2-.45Z",rotation=0f,mirror=false,evenOdd=true,strokeWidth=0f),
  FacetPart("M10.55 12a1.45 1.45 0 1 0 2.9 0a1.45 1.45 0 1 0 -2.9 0Z",rotation=0f,mirror=false,evenOdd=false,strokeWidth=0f)),
 "edge" to listOf(
  FacetPart("M4.5 7.8V6.2q0-1.7 1.7-1.7h1.6m8.4 0h1.6q1.7 0 1.7 1.7v1.6m0 8.4v1.6q0 1.7-1.7 1.7h-1.6m-8.4 0H6.2q-1.7 0-1.7-1.7v-1.6",rotation=0f,mirror=false,evenOdd=false,strokeWidth=2.4f),
  FacetPart("M10.1 8.5H13.9A1.6 1.6 0 0 1 15.5 10.1V13.9A1.6 1.6 0 0 1 13.9 15.5H10.1A1.6 1.6 0 0 1 8.5 13.9V10.1A1.6 1.6 0 0 1 10.1 8.5Z",rotation=0f,mirror=false,evenOdd=false,strokeWidth=0f)),
 "shadow" to listOf(
  FacetPart("M6 3.7H13.9A2.3 2.3 0 0 1 16.2 6V13.9A2.3 2.3 0 0 1 13.9 16.2H6A2.3 2.3 0 0 1 3.7 13.9V6A2.3 2.3 0 0 1 6 3.7Z",rotation=0f,mirror=false,evenOdd=false,strokeWidth=0f),
  FacetPart("M10.2 19.2h6.5q2.5 0 2.5-2.5v-6.5",rotation=0f,mirror=false,evenOdd=false,strokeWidth=2.45f)),
 "position" to listOf(
  FacetPart("M12 2.7 8.8 6h2v4.8H6V8.8L2.7 12 6 15.2v-2h4.8V18h-2l3.2 3.3 3.2-3.3h-2v-4.8H18v2l3.3-3.2L18 8.8v2h-4.8V6h2Z",rotation=0f,mirror=false,evenOdd=true,strokeWidth=0f)),
 "color" to listOf(
  FacetPart("M12 3c-3.5 4.8-6.7 8.3-6.7 11.2a6.7 6.7 0 1 0 13.4 0C18.7 11.3 15.5 7.8 12 3ZM8 14.5c0 2.3 1.7 4 3.6 4a.84.84 0 0 0 0-1.68c-1.1 0-1.9-1.1-1.9-2.32a.85.85 0 0 0-1.7 0Z",rotation=0f,mirror=false,evenOdd=true,strokeWidth=0f)),
 "minus" to listOf(
  FacetPart("M5.7 10.6H18.3A1.4 1.4 0 0 1 19.7 12V12A1.4 1.4 0 0 1 18.3 13.4H5.7A1.4 1.4 0 0 1 4.3 12V12A1.4 1.4 0 0 1 5.7 10.6Z",rotation=0f,mirror=false,evenOdd=false,strokeWidth=0f)),
 "star" to listOf(
  FacetPart("M11.2 4q.8-1.4 1.6 0l2.1 4.4 4.8.7q1.5.2.5 1.3l-3.5 3.4.8 4.7q.3 1.5-1.1.8L12 17l-4.4 2.3q-1.4.7-1.1-.8l.8-4.7-3.5-3.4q-1-1.1.5-1.3l4.8-.7Z",rotation=0f,mirror=false,evenOdd=true,strokeWidth=0f)),
 "help" to listOf(
  FacetPart("M12 3a9 9 0 1 1 0 18a9 9 0 1 1 0-18ZM8.9 9.2a3.2 3.2 0 1 1 5.5 2.3c-1.4 1.2-1.5 1.1-1.5 2.3h-2c0-2 .4-2.4 2.2-3.9.9-.8.3-2-1-2-.9 0-1.4.5-1.6 1.3ZM12 16a1.2 1.2 0 1 0 0 2.4 1.2 1.2 0 1 0 0-2.4Z",rotation=0f,mirror=false,evenOdd=true,strokeWidth=0f)),
 "search" to listOf(
  FacetPart("M10.25 3.6a6.65 6.65 0 1 1 0 13.3 6.65 6.65 0 1 1 0-13.3Zm0 2.5a4.15 4.15 0 1 0 0 8.3 4.15 4.15 0 1 0 0-8.3Z",rotation=0f,mirror=false,evenOdd=true,strokeWidth=0f),
  FacetPart("m15.05 15.05 4.5 4.5",rotation=0f,mirror=false,evenOdd=false,strokeWidth=2.65f)),
 "sort" to listOf(
  FacetPart("M4.8 5.2H19.2A1.2 1.2 0 0 1 20.4 6.4V6.5A1.2 1.2 0 0 1 19.2 7.7H4.8A1.2 1.2 0 0 1 3.6 6.5V6.4A1.2 1.2 0 0 1 4.8 5.2Z",rotation=0f,mirror=false,evenOdd=false,strokeWidth=0f),
  FacetPart("M4.8 10.9H13.5A1.2 1.2 0 0 1 14.7 12.1V12.2A1.2 1.2 0 0 1 13.5 13.4H4.8A1.2 1.2 0 0 1 3.6 12.2V12.1A1.2 1.2 0 0 1 4.8 10.9Z",rotation=0f,mirror=false,evenOdd=false,strokeWidth=0f),
  FacetPart("M4.8 16.6H9.7A1.2 1.2 0 0 1 10.9 17.8V17.9A1.2 1.2 0 0 1 9.7 19.1H4.8A1.2 1.2 0 0 1 3.6 17.9V17.8A1.2 1.2 0 0 1 4.8 16.6Z",rotation=0f,mirror=false,evenOdd=false,strokeWidth=0f),
  FacetPart("M17.2 11.5h2v5.3h2.5l-3.5 4-3.5-4h2.5Z",rotation=0f,mirror=false,evenOdd=true,strokeWidth=0f)),
 "check" to listOf(
  FacetPart("m5.6 12 4.4 4.4 8.4-8.5",rotation=0f,mirror=false,evenOdd=false,strokeWidth=2.8f)),
 "back" to listOf(
  FacetPart("M4.1 11.2 9.5 5.8q.64-.64.64.26v4.5h9.3a1.44 1.44 0 0 1 0 2.88h-9.3v4.5q0 .9-.64.26l-5.4-5.4q-.8-.8 0-1.6Z",rotation=0f,mirror=false,evenOdd=true,strokeWidth=0f)),
 "next" to listOf(
  FacetPart("M4.1 11.2 9.5 5.8q.64-.64.64.26v4.5h9.3a1.44 1.44 0 0 1 0 2.88h-9.3v4.5q0 .9-.64.26l-5.4-5.4q-.8-.8 0-1.6Z",rotation=0f,mirror=true,evenOdd=true,strokeWidth=0f)),
 "down" to listOf(
  FacetPart("M5.8 9.2 12 15.4l6.2-6.2",rotation=0f,mirror=false,evenOdd=false,strokeWidth=2.6f)),
 "up" to listOf(
  FacetPart("M5.8 9.2 12 15.4l6.2-6.2",rotation=180f,mirror=false,evenOdd=false,strokeWidth=2.6f)),
 "close" to listOf(
  FacetPart("m6.4 6.4 11.2 11.2m0-11.2L6.4 17.6",rotation=0f,mirror=false,evenOdd=false,strokeWidth=2.6f)),
 "grid" to listOf(
  FacetPart("M5.5 3.6H9.2A1.9 1.9 0 0 1 11.1 5.5V9.2A1.9 1.9 0 0 1 9.2 11.1H5.5A1.9 1.9 0 0 1 3.6 9.2V5.5A1.9 1.9 0 0 1 5.5 3.6Z",rotation=0f,mirror=false,evenOdd=false,strokeWidth=0f),
  FacetPart("M5.5 12.9H9.2A1.9 1.9 0 0 1 11.1 14.8V18.5A1.9 1.9 0 0 1 9.2 20.4H5.5A1.9 1.9 0 0 1 3.6 18.5V14.8A1.9 1.9 0 0 1 5.5 12.9Z",rotation=0f,mirror=false,evenOdd=false,strokeWidth=0f),
  FacetPart("M14.8 3.6H18.5A1.9 1.9 0 0 1 20.4 5.5V9.2A1.9 1.9 0 0 1 18.5 11.1H14.8A1.9 1.9 0 0 1 12.9 9.2V5.5A1.9 1.9 0 0 1 14.8 3.6Z",rotation=0f,mirror=false,evenOdd=false,strokeWidth=0f),
  FacetPart("M14.8 12.9H18.5A1.9 1.9 0 0 1 20.4 14.8V18.5A1.9 1.9 0 0 1 18.5 20.4H14.8A1.9 1.9 0 0 1 12.9 18.5V14.8A1.9 1.9 0 0 1 14.8 12.9Z",rotation=0f,mirror=false,evenOdd=false,strokeWidth=0f)),
 "laporan" to listOf(
  FacetPart("M5.4 11.2H7.1A1.2 1.2 0 0 1 8.3 12.4V18.6A1.2 1.2 0 0 1 7.1 19.8H5.4A1.2 1.2 0 0 1 4.2 18.6V12.4A1.2 1.2 0 0 1 5.4 11.2Z",rotation=0f,mirror=false,evenOdd=false,strokeWidth=0f),
  FacetPart("M11.2 7.6H12.9A1.2 1.2 0 0 1 14.1 8.8V18.6A1.2 1.2 0 0 1 12.9 19.8H11.2A1.2 1.2 0 0 1 10 18.6V8.8A1.2 1.2 0 0 1 11.2 7.6Z",rotation=0f,mirror=false,evenOdd=false,strokeWidth=0f),
  FacetPart("M17 3.6H18.7A1.2 1.2 0 0 1 19.9 4.8V18.6A1.2 1.2 0 0 1 18.7 19.8H17A1.2 1.2 0 0 1 15.8 18.6V4.8A1.2 1.2 0 0 1 17 3.6Z",rotation=0f,mirror=false,evenOdd=false,strokeWidth=0f)),
 "details" to listOf(
  FacetPart("M6.6 3.5H14l5.1 5.1v10a1.9 1.9 0 0 1-1.9 1.9H6.6a1.9 1.9 0 0 1-1.9-1.9V5.4a1.9 1.9 0 0 1 1.9-1.9Zm7.1 1.5v4h4ZM8.4 12a.9.9 0 0 0 0 1.8h7.2a.9.9 0 0 0 0-1.8Zm0 4a.9.9 0 0 0 0 1.8h4.5a.9.9 0 0 0 0-1.8Z",rotation=0f,mirror=false,evenOdd=true,strokeWidth=0f)),
 "send" to listOf(
  FacetPart("M4 10.15 19.85 3.5q.8-.3.55.52l-5.65 16.2q-.3.85-.75.1l-3.65-6.45 6.05-6.3-7.8 5.45L4 11.1q-.85-.38 0-.95Z",rotation=0f,mirror=false,evenOdd=true,strokeWidth=0f)),
 "backspace" to listOf(
  FacetPart("M9 4.9h9.5q2.2 0 2.2 2.2v9.8q0 2.2-2.2 2.2H9L2.8 12ZM11.5 8.5l-1.4 1.4 2.2 2.1-2.2 2.1 1.4 1.4 2.1-2.1 2.2 2.1 1.4-1.4-2.2-2.1 2.2-2.1-1.4-1.4-2.2 2.1Z",rotation=0f,mirror=false,evenOdd=true,strokeWidth=0f)),
 "refresh" to listOf(
  FacetPart("M20.3 3.6v7.1h-7l2.7-2.7A6.1 6.1 0 0 0 6.5 7L4.6 5a8.8 8.8 0 0 1 13.2 1.1ZM3.7 20.4v-7.1h7l-2.7 2.7a6.1 6.1 0 0 0 9.5 1l1.9 2a8.8 8.8 0 0 1-13.2-1.1Z",rotation=0f,mirror=false,evenOdd=true,strokeWidth=0f)),
 "gear" to listOf(
  FacetPart("M9.744 5.612Q10.052 5.485 10.212 4.886L10.558 3.589Q10.718 2.991 11.333 2.991L12.667 2.991Q13.282 2.991 13.442 3.589L13.788 4.886Q13.948 5.485 14.256 5.612L14.922 5.888Q15.229 6.016 15.765 5.705L16.927 5.033Q17.464 4.723 17.899 5.158L18.842 6.101Q19.277 6.536 18.967 7.073L18.295 8.235Q17.984 8.771 18.112 9.078L18.388 9.744Q18.515 10.052 19.114 10.212L20.411 10.558Q21.009 10.718 21.009 11.333L21.009 12.667Q21.009 13.282 20.411 13.442L19.114 13.788Q18.515 13.948 18.388 14.256L18.112 14.922Q17.984 15.229 18.295 15.765L18.967 16.927Q19.277 17.464 18.842 17.899L17.899 18.842Q17.464 19.277 16.927 18.967L15.765 18.295Q15.229 17.984 14.922 18.112L14.256 18.388Q13.948 18.515 13.788 19.114L13.442 20.411Q13.282 21.009 12.667 21.009L11.333 21.009Q10.718 21.009 10.558 20.411L10.212 19.114Q10.052 18.515 9.744 18.388L9.078 18.112Q8.771 17.984 8.235 18.295L7.073 18.967Q6.536 19.277 6.101 18.842L5.158 17.899Q4.723 17.464 5.033 16.927L5.705 15.765Q6.016 15.229 5.888 14.922L5.612 14.256Q5.485 13.948 4.886 13.788L3.589 13.442Q2.991 13.282 2.991 12.667L2.991 11.333Q2.991 10.718 3.589 10.558L4.886 10.212Q5.485 10.052 5.612 9.744L5.888 9.078Q6.016 8.771 5.705 8.235L5.033 7.073Q4.723 6.536 5.158 6.101L6.101 5.158Q6.536 4.723 7.073 5.033L8.235 5.705Q8.771 6.016 9.078 5.888L9.744 5.612ZM12 8.6a3.4 3.4 0 1 0 0 6.8a3.4 3.4 0 1 0 0-6.8Z",rotation=0f,mirror=false,evenOdd=true,strokeWidth=0f)),
 "theme" to listOf(
  FacetPart("M12 3a9 9 0 1 1 0 18a9 9 0 1 1 0-18ZM12 5a7 7 0 0 0 0 14Z",rotation=0f,mirror=false,evenOdd=true,strokeWidth=0f)),
 "moon" to listOf(
  FacetPart("M20.1 14.2A8.5 8.5 0 0 1 9.7 3.9a8.7 8.7 0 1 0 10.4 10.3Z",rotation=0f,mirror=false,evenOdd=true,strokeWidth=0f)),
 "sun" to listOf(
  FacetPart("M7.5 12a4.5 4.5 0 1 0 9 0a4.5 4.5 0 1 0 -9 0Z",rotation=0f,mirror=false,evenOdd=false,strokeWidth=0f),
  FacetPart("M12 2.2H12A1.1 1.1 0 0 1 13.1 3.3V4.3A1.1 1.1 0 0 1 12 5.4H12A1.1 1.1 0 0 1 10.9 4.3V3.3A1.1 1.1 0 0 1 12 2.2Z",rotation=0f,mirror=false,evenOdd=false,strokeWidth=0f),
  FacetPart("M12 2.2H12A1.1 1.1 0 0 1 13.1 3.3V4.3A1.1 1.1 0 0 1 12 5.4H12A1.1 1.1 0 0 1 10.9 4.3V3.3A1.1 1.1 0 0 1 12 2.2Z",rotation=45f,mirror=false,evenOdd=false,strokeWidth=0f),
  FacetPart("M12 2.2H12A1.1 1.1 0 0 1 13.1 3.3V4.3A1.1 1.1 0 0 1 12 5.4H12A1.1 1.1 0 0 1 10.9 4.3V3.3A1.1 1.1 0 0 1 12 2.2Z",rotation=90f,mirror=false,evenOdd=false,strokeWidth=0f),
  FacetPart("M12 2.2H12A1.1 1.1 0 0 1 13.1 3.3V4.3A1.1 1.1 0 0 1 12 5.4H12A1.1 1.1 0 0 1 10.9 4.3V3.3A1.1 1.1 0 0 1 12 2.2Z",rotation=135f,mirror=false,evenOdd=false,strokeWidth=0f),
  FacetPart("M12 2.2H12A1.1 1.1 0 0 1 13.1 3.3V4.3A1.1 1.1 0 0 1 12 5.4H12A1.1 1.1 0 0 1 10.9 4.3V3.3A1.1 1.1 0 0 1 12 2.2Z",rotation=180f,mirror=false,evenOdd=false,strokeWidth=0f),
  FacetPart("M12 2.2H12A1.1 1.1 0 0 1 13.1 3.3V4.3A1.1 1.1 0 0 1 12 5.4H12A1.1 1.1 0 0 1 10.9 4.3V3.3A1.1 1.1 0 0 1 12 2.2Z",rotation=225f,mirror=false,evenOdd=false,strokeWidth=0f),
  FacetPart("M12 2.2H12A1.1 1.1 0 0 1 13.1 3.3V4.3A1.1 1.1 0 0 1 12 5.4H12A1.1 1.1 0 0 1 10.9 4.3V3.3A1.1 1.1 0 0 1 12 2.2Z",rotation=270f,mirror=false,evenOdd=false,strokeWidth=0f),
  FacetPart("M12 2.2H12A1.1 1.1 0 0 1 13.1 3.3V4.3A1.1 1.1 0 0 1 12 5.4H12A1.1 1.1 0 0 1 10.9 4.3V3.3A1.1 1.1 0 0 1 12 2.2Z",rotation=315f,mirror=false,evenOdd=false,strokeWidth=0f)),
 "device" to listOf(
  FacetPart("M8.9 2.9h6.2a2.9 2.9 0 0 1 2.9 2.9v12.4a2.9 2.9 0 0 1-2.9 2.9H8.9A2.9 2.9 0 0 1 6 18.2V5.8a2.9 2.9 0 0 1 2.9-2.9ZM9.45 5.35q-.95 0-.95.95v9.2q0 .95.95.95h5.1q.95 0 .95-.95V6.3q0-.95-.95-.95ZM10.7 18.05a.7.7 0 0 0 0 1.4h2.6a.7.7 0 0 0 0-1.4Z",rotation=0f,mirror=false,evenOdd=true,strokeWidth=0f)),
 "calendar" to listOf(
  FacetPart("M6.2 5.2h11.6a2.8 2.8 0 0 1 2.8 2.8v9.8a2.8 2.8 0 0 1-2.8 2.8H6.2a2.8 2.8 0 0 1-2.8-2.8V8a2.8 2.8 0 0 1 2.8-2.8ZM5.3 10v7.3q0 1.2 1.2 1.2h11q1.2 0 1.2-1.2V10Z",rotation=0f,mirror=false,evenOdd=true,strokeWidth=0f),
  FacetPart("M8.2 3.2H8.2A1 1 0 0 1 9.2 4.2V6.9A1 1 0 0 1 8.2 7.9H8.2A1 1 0 0 1 7.2 6.9V4.2A1 1 0 0 1 8.2 3.2Z",rotation=0f,mirror=false,evenOdd=false,strokeWidth=0f),
  FacetPart("M15.8 3.2H15.8A1 1 0 0 1 16.8 4.2V6.9A1 1 0 0 1 15.8 7.9H15.8A1 1 0 0 1 14.8 6.9V4.2A1 1 0 0 1 15.8 3.2Z",rotation=0f,mirror=false,evenOdd=false,strokeWidth=0f),
  FacetPart("M7.4 13.25a1 1 0 1 0 2 0a1 1 0 1 0 -2 0Z",rotation=0f,mirror=false,evenOdd=false,strokeWidth=0f),
  FacetPart("M11 13.25a1 1 0 1 0 2 0a1 1 0 1 0 -2 0Z",rotation=0f,mirror=false,evenOdd=false,strokeWidth=0f),
  FacetPart("M14.6 13.25a1 1 0 1 0 2 0a1 1 0 1 0 -2 0Z",rotation=0f,mirror=false,evenOdd=false,strokeWidth=0f),
  FacetPart("M7.4 16.3a1 1 0 1 0 2 0a1 1 0 1 0 -2 0Z",rotation=0f,mirror=false,evenOdd=false,strokeWidth=0f),
  FacetPart("M11 16.3a1 1 0 1 0 2 0a1 1 0 1 0 -2 0Z",rotation=0f,mirror=false,evenOdd=false,strokeWidth=0f)),
 "vibrate" to listOf(
  FacetPart("M10.3 4h3.4a2.4 2.4 0 0 1 2.4 2.4v11.2a2.4 2.4 0 0 1-2.4 2.4h-3.4a2.4 2.4 0 0 1-2.4-2.4V6.4A2.4 2.4 0 0 1 10.3 4ZM10 7v9h4V7Z",rotation=0f,mirror=false,evenOdd=true,strokeWidth=0f),
  FacetPart("M5.1 7.3q-3.2 4.7 0 9.4m13.8-9.4q3.2 4.7 0 9.4",rotation=0f,mirror=false,evenOdd=false,strokeWidth=2f)),
 "tolerance" to listOf(
  FacetPart("M4.5 5.2H19.5A0.8 0.8 0 0 1 20.3 6V6A0.8 0.8 0 0 1 19.5 6.8H4.5A0.8 0.8 0 0 1 3.7 6V6A0.8 0.8 0 0 1 4.5 5.2Z",rotation=0f,mirror=false,evenOdd=false,strokeWidth=0f),
  FacetPart("M4.5 11.2H19.5A0.8 0.8 0 0 1 20.3 12V12A0.8 0.8 0 0 1 19.5 12.8H4.5A0.8 0.8 0 0 1 3.7 12V12A0.8 0.8 0 0 1 4.5 11.2Z",rotation=0f,mirror=false,evenOdd=false,strokeWidth=0f),
  FacetPart("M4.5 17.2H19.5A0.8 0.8 0 0 1 20.3 18V18A0.8 0.8 0 0 1 19.5 18.8H4.5A0.8 0.8 0 0 1 3.7 18V18A0.8 0.8 0 0 1 4.5 17.2Z",rotation=0f,mirror=false,evenOdd=false,strokeWidth=0f),
  FacetPart("M7.55 3.8H8.35A1.35 1.35 0 0 1 9.7 5.15V6.85A1.35 1.35 0 0 1 8.35 8.2H7.55A1.35 1.35 0 0 1 6.2 6.85V5.15A1.35 1.35 0 0 1 7.55 3.8Z",rotation=0f,mirror=false,evenOdd=false,strokeWidth=0f),
  FacetPart("M15.05 9.8H15.85A1.35 1.35 0 0 1 17.2 11.15V12.85A1.35 1.35 0 0 1 15.85 14.2H15.05A1.35 1.35 0 0 1 13.7 12.85V11.15A1.35 1.35 0 0 1 15.05 9.8Z",rotation=0f,mirror=false,evenOdd=false,strokeWidth=0f),
  FacetPart("M9.55 15.8H10.35A1.35 1.35 0 0 1 11.7 17.15V18.85A1.35 1.35 0 0 1 10.35 20.2H9.55A1.35 1.35 0 0 1 8.2 18.85V17.15A1.35 1.35 0 0 1 9.55 15.8Z",rotation=0f,mirror=false,evenOdd=false,strokeWidth=0f)),
 "info" to listOf(
  FacetPart("M12 3a9 9 0 1 1 0 18a9 9 0 1 1 0-18ZM12 6.6a1.3 1.3 0 1 0 0 2.6 1.3 1.3 0 1 0 0-2.6ZM10.8 10.6h2.4v6.6h-2.4Z",rotation=0f,mirror=false,evenOdd=true,strokeWidth=0f)),
)
val FACET_GLYPH_IDS:Set<String> get()=facetGlyphs.keys
// Optical weight, not a new glyph family. Compact strokes and signs
// occupy slightly more of the same 24-unit frame; mirror pairs stay exact.
internal fun facetOpticalScale(id:String):Float=when(id){
 "text","plus","minus","check"->1.08f
 "close"->1.12f
 else->1f
}
@Composable fun IkonFacet(id:String,warna:Color,ukuran:Dp=24.dp){
 val bagian=facetGlyphs.getValue(id)
 val paths=remember(id){bagian.map{p->
  PathParser().parsePathString(p.data).toPath().apply{
   if(p.evenOdd)fillType=PathFillType.EvenOdd
  }
 }}
 Canvas(Modifier.size(ukuran)){
  val s=minOf(size.width,size.height)/24f
  val cv=drawContext.canvas
  cv.save();cv.translate((size.width-24f*s)/2f,(size.height-24f*s)/2f);cv.scale(s,s)
  val optical=facetOpticalScale(id)
  if(optical!=1f){cv.translate(12f,12f);cv.scale(optical,optical);cv.translate(-12f,-12f)}
  bagian.forEachIndexed{i,p->
   cv.save()
   if(p.mirror){cv.translate(24f,0f);cv.scale(-1f,1f)}
   if(p.rotation!=0f){cv.translate(12f,12f);cv.rotate(p.rotation);cv.translate(-12f,-12f)}
   val cor=warna.copy(alpha=warna.alpha*p.opacity)
   if(p.strokeWidth>0f)drawPath(paths[i],cor,style=Stroke(p.strokeWidth,cap=StrokeCap.Round,join=StrokeJoin.Round))
   else drawPath(paths[i],cor)
   cv.restore()
  }
  cv.restore()
 }
}
