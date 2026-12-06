package com.thanhmio.vangsoremote.dsp

interface DspProtocolDriver {
    val familyId: String
    fun buildVolumeFrame(channelId: Byte, volume: Int): ByteArray
    fun buildMuteFrame(channelId: Byte, muted: Boolean): ByteArray
    fun buildFeedbackFrame(level: Int): ByteArray
    fun buildEqBandFrame(channel: EqChannel, band: EqBand): ByteArray
    fun buildRecallModeFrame(modeIndex: Int): ByteArray
    fun buildSaveModeFrame(modeIndex: Int): ByteArray
}

object ProtocolDriverFactory {
    fun getDriver(familyId: String): DspProtocolDriver {
        return when (familyId) {
            "x_series" -> XSeriesProtocolDriver()
            else -> GenericProtocolDriver(familyId)
        }
    }
}

class XSeriesProtocolDriver : DspProtocolDriver {
    override val familyId: String = "x_series"

    private val header1: Byte = 0x55
    private val header2: Byte = 0xAA.toByte()

    override fun buildVolumeFrame(channelId: Byte, volume: Int): ByteArray =
        wrapFrame(byteArrayOf(0x10, channelId, volume.coerceIn(0, 84).toByte()))

    override fun buildMuteFrame(channelId: Byte, muted: Boolean): ByteArray =
        wrapFrame(byteArrayOf(0x11, channelId, if (muted) 1 else 0))

    override fun buildFeedbackFrame(level: Int): ByteArray =
        wrapFrame(byteArrayOf(0x2A, level.coerceIn(0, 3).toByte()))

    override fun buildEqBandFrame(channel: EqChannel, band: EqBand): ByteArray {
        val blockId: Byte = when (channel) {
            EqChannel.MUSIC -> 0x20
            EqChannel.MIC -> 0x2C
            EqChannel.MAIN -> 0x30
            EqChannel.SUB -> 0x34
            EqChannel.CENTER -> 0x38
            EqChannel.SURR -> 0x3C
        }
        val freqInt = band.freqHz.toInt().coerceIn(20, 20000)
        val gainByte = ((band.gainDb + 15f) * 10f).toInt().coerceIn(0, 300)
        val qByte = (band.q * 10f).toInt().coerceIn(4, 150)

        return wrapFrame(
            byteArrayOf(
                blockId,
                band.index.toByte(),
                ((freqInt shr 8) and 0xFF).toByte(),
                (freqInt and 0xFF).toByte(),
                ((gainByte shr 8) and 0xFF).toByte(),
                (gainByte and 0xFF).toByte(),
                qByte.toByte()
            )
        )
    }

    override fun buildRecallModeFrame(modeIndex: Int): ByteArray =
        wrapFrame(byteArrayOf(0x50, modeIndex.coerceIn(1, 6).toByte()))

    override fun buildSaveModeFrame(modeIndex: Int): ByteArray =
        wrapFrame(byteArrayOf(0x51, modeIndex.coerceIn(1, 6).toByte()))

    private fun wrapFrame(payload: ByteArray): ByteArray {
        val len = payload.size.toByte()
        var checksum = len.toInt() and 0xFF
        for (b in payload) checksum = (checksum + (b.toInt() and 0xFF)) and 0xFF
        return byteArrayOf(header1, header2, len) + payload + byteArrayOf(checksum.toByte())
    }
}

class GenericProtocolDriver(override val familyId: String) : DspProtocolDriver {
    private val delegate = XSeriesProtocolDriver()
    override fun buildVolumeFrame(channelId: Byte, volume: Int) = delegate.buildVolumeFrame(channelId, volume)
    override fun buildMuteFrame(channelId: Byte, muted: Boolean) = delegate.buildMuteFrame(channelId, muted)
    override fun buildFeedbackFrame(level: Int) = delegate.buildFeedbackFrame(level)
    override fun buildEqBandFrame(channel: EqChannel, band: EqBand) = delegate.buildEqBandFrame(channel, band)
    override fun buildRecallModeFrame(modeIndex: Int) = delegate.buildRecallModeFrame(modeIndex)
    override fun buildSaveModeFrame(modeIndex: Int) = delegate.buildSaveModeFrame(modeIndex)
}
