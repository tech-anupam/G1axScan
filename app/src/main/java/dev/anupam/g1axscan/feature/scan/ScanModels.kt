package dev.anupam.g1axscan.feature.scan

enum class ScanCaptureMode(val label: String) {
    SINGLE("Single"),
    BATCH("Batch"),
    ID_CARD("ID Card"),
    QR("QR"),
    BOOK("Book")
}

data class QrResult(
    val raw: String,
    val formatLabel: String,
    val kind: String,
    val isUrl: Boolean
) {
    companion object {
        fun parse(raw: String, formatLabel: String): QrResult {
            val lower = raw.trim().lowercase()
            val (kind, isUrl) = when {
                lower.startsWith("upi://") -> "UPI Payment" to true
                lower.startsWith("http://") || lower.startsWith("https://") -> "Website Link" to true
                lower.startsWith("wifi:") -> "Wi-Fi Config" to false
                lower.startsWith("mailto:") -> "Email" to true
                lower.startsWith("tel:") -> "Phone" to true
                lower.startsWith("begin:vcard") -> "Contact Card" to false
                else -> "Text" to false
            }
            return QrResult(raw = raw, formatLabel = formatLabel, kind = kind, isUrl = isUrl)
        }
    }
}
