package com.thanhmio.vangsoremote.dsp

import kotlin.math.roundToInt

interface DspProtocolDriver {
    val familyId: String
    fun buildPingFrame(): ByteArray
    fun buildReadMicBlockFrame(): ByteArray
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
            "db_pro2" -> DbPro2ProtocolDriver()
            else -> XSeriesProtocolDriver()
        }
    }
}

class XSeriesProtocolDriver : DspProtocolDriver {
    override val familyId: String = "x_series"

    companion object {
        const val BLOCK_SYSTEM = 0x0C
        const val BLOCK_MUSIC = 0x0D
        const val BLOCK_MIC = 0x2C
        const val BLOCK_ECHO = 0x3C
        const val BLOCK_REVERB = 0x5C
        const val BLOCK_MAIN = 0x7C
        const val BLOCK_SUB = 0x9C
        const val BLOCK_CENTER = 0xBC
        const val BLOCK_SURR = 0xDC

        const val OP_READ = 0x01
        const val OP_PING = 0x02
        const val OP_WRITE = 0x03

        const val PEQ_START_OFFSET = 16
        const val PEQ_STRIDE = 6
    }

    private val micBlockBuffer = ByteArray(PEQ_START_OFFSET + 15 * PEQ_STRIDE)

    private fun x5Checksum(lengthByte: Int, blockId: Int): Int {
        val w0 = (lengthByte and 0xFF) or ((blockId and 0xFF) shl 8)
        val count = (lengthByte and 0xFF) ushr 1
        val acc = (w0 * count) and 0xFFFF
        return (acc shl 2) and 0xFFFF
    }

    fun buildX5Packet(blockId: Int, opCode: Int, payload: ByteArray = ByteArray(0)): ByteArray {
        val lengthByte = (payload.size + 3) and 0xFF
        val chk = x5Checksum(lengthByte, blockId)
        val hdr23 = ((opCode and 0xFF) or chk) and 0xFFFF
        val out = ByteArray(4 + payload.size)
        out[0] = lengthByte.toByte()
        out[1] = (blockId and 0xFF).toByte()
        out[2] = (hdr23 and 0xFF).toByte()
        out[3] = ((hdr23 ushr 8) and 0xFF).toByte()
        payload.copyInto(out, destinationOffset = 4)
        return out
    }

    override fun buildPingFrame(): ByteArray = buildX5Packet(0x00, OP_PING)
    override fun buildReadMicBlockFrame(): ByteArray = buildX5Packet(BLOCK_MIC, OP_READ)

    override fun buildVolumeFrame(channelId: Byte, volume: Int): ByteArray =
        buildX5Packet(BLOCK_SYSTEM, OP_WRITE, byteArrayOf(channelId, volume.coerceIn(0, 84).toByte()))

    override fun buildMuteFrame(channelId: Byte, muted: Boolean): ByteArray =
        buildX5Packet(BLOCK_SYSTEM, OP_WRITE, byteArrayOf(channelId, if (muted) 1 else 0))

    override fun buildFeedbackFrame(level: Int): ByteArray {
        micBlockBuffer[0] = level.coerceIn(0, 3).toByte()
        return buildX5Packet(BLOCK_MIC, OP_WRITE, micBlockBuffer.copyOf())
    }

    override fun buildEqBandFrame(channel: EqChannel, band: EqBand): ByteArray {
        val blockId = when (channel) {
            EqChannel.MUSIC -> BLOCK_MUSIC
            EqChannel.MIC -> BLOCK_MIC
            EqChannel.MAIN -> BLOCK_MAIN
            EqChannel.SUB -> BLOCK_SUB
            EqChannel.CENTER -> BLOCK_CENTER
            EqChannel.SURR -> BLOCK_SURR
        }
        val idx = (band.index - 1).coerceIn(0, 14)
        val off = PEQ_START_OFFSET + idx * PEQ_STRIDE
        val freqVal = band.freqHz.roundToInt().coerceIn(20, 20000)
        val gainVal = (band.gainDb * 10f).roundToInt().coerceIn(-200, 200)
        val qVal = (band.q * 100f).roundToInt().coerceIn(40, 3200)

        if (channel == EqChannel.MIC) {
            writeLe16(micBlockBuffer, off, freqVal)
            writeLe16(micBlockBuffer, off + 2, gainVal)
            writeLe16(micBlockBuffer, off + 4, qVal)
            return buildX5Packet(BLOCK_MIC, OP_WRITE, micBlockBuffer.copyOf())
        }

        val singleBuf = ByteArray(6)
        writeLe16(singleBuf, 0, freqVal)
        writeLe16(singleBuf, 2, gainVal)
        writeLe16(singleBuf, 4, qVal)
        return buildX5Packet(blockId, OP_WRITE, singleBuf)
    }

    override fun buildRecallModeFrame(modeIndex: Int): ByteArray =
        buildX5Packet(BLOCK_SYSTEM, OP_READ, byteArrayOf(modeIndex.coerceIn(1, 6).toByte()))

    override fun buildSaveModeFrame(modeIndex: Int): ByteArray =
        buildX5Packet(BLOCK_SYSTEM, OP_WRITE, byteArrayOf(modeIndex.coerceIn(1, 6).toByte()))

    private fun writeLe16(buf: ByteArray, offset: Int, value: Int) {
        buf[offset] = (value and 0xFF).toByte()
        buf[offset + 1] = ((value shr 8) and 0xFF).toByte()
    }
}

/**
 * Giao thuc chuan dB Acoustic PRO2 (57600 8N1 / TCP 192.168.168.168:8889)
 */
class DbPro2ProtocolDriver : DspProtocolDriver {
    override val familyId: String = "db_pro2"

    companion object {
        const val SYS_SAVE_MODE = 0x01
        const val SYS_CALL_MODE = 0x02
        const val SYS_MUSIC_VOL = 0x20
        const val SYS_MIC_VOL = 0x21
        const val SYS_EFFECT_VOL = 0x22
    }

    private fun buildDbPro2Packet(body: ByteArray): ByteArray {
        val len = 3 + body.size + 1
        val out = ByteArray(len)
        out[0] = 0xFC.toByte()
        out[1] = 0xB9.toByte()
        out[2] = (len - 3).toByte()
        body.copyInto(out, destinationOffset = 3)
        var sum = out[0].toInt() and 0xFF
        for (i in 3 until len - 1) {
            sum += (out[i].toInt() and 0xFF)
        }
        out[len - 1] = ((sum and 0xFF) xor (out[1].toInt() and 0xFF)).toByte()
        return out
    }

    // GetConnection: FC B9 06 A7 0A 30 11 00 57
    override fun buildPingFrame(): ByteArray =
        buildDbPro2Packet(byteArrayOf(0xA7.toByte(), 0x0A, 0x30, 0x11, 0x00))

    // GetOnline (Keep-Alive): FC B9 06 A7 0A 30 66 00 FA
    override fun buildReadMicBlockFrame(): ByteArray =
        buildDbPro2Packet(byteArrayOf(0xA7.toByte(), 0x0A, 0x30, 0x66, 0x00))

    // GetReadSystemModule (7 bytes): FC B9 04 A0 0A <paramAddr> <chk>
    fun buildReadSystemParam(paramAddr: Int): ByteArray =
        buildDbPro2Packet(byteArrayOf(0xA0.toByte(), 0x0A, paramAddr.toByte()))

    // GetReadDeviceModeName (9 bytes): FC B9 06 A0 0A 00 <modeZeroBased> 00 <chk>
    fun buildReadModeName(modeZeroBased: Int): ByteArray =
        buildDbPro2Packet(byteArrayOf(0xA0.toByte(), 0x0A, 0x00, modeZeroBased.toByte(), 0x00))

    // GetWriteSystemModule (9 bytes): FC B9 06 A7 0A <paramAddr> <lo> <hi> <chk>
    fun buildWriteSystemParam(paramAddr: Int, value: Int): ByteArray =
        buildDbPro2Packet(
            byteArrayOf(
                0xA7.toByte(), 0x0A,
                paramAddr.toByte(),
                (value and 0xFF).toByte(),
                ((value shr 8) and 0xFF).toByte()
            )
        )

    override fun buildVolumeFrame(channelId: Byte, volume: Int): ByteArray {
        val paramAddr = when (channelId.toInt()) {
            0x01 -> SYS_MUSIC_VOL
            0x02 -> SYS_MIC_VOL
            else -> SYS_EFFECT_VOL
        }
        return buildWriteSystemParam(paramAddr, volume.coerceIn(0, 84))
    }

    override fun buildMuteFrame(channelId: Byte, muted: Boolean): ByteArray {
        val paramAddr = when (channelId.toInt()) {
            0x01 -> SYS_MUSIC_VOL
            0x02 -> SYS_MIC_VOL
            else -> SYS_EFFECT_VOL
        }
        return buildWriteSystemParam(paramAddr, if (muted) 0 else 30)
    }

    override fun buildFeedbackFrame(level: Int): ByteArray =
        buildWriteSystemParam(0x03, level.coerceIn(0, 4))

    override fun buildEqBandFrame(channel: EqChannel, band: EqBand): ByteArray {
        val freq = band.freqHz.roundToInt().coerceIn(20, 20000)
        val gain = ((band.gainDb + 15f) * 10f).roundToInt().coerceIn(0, 300)
        val q = (band.q * 10f).roundToInt().coerceIn(4, 150)
        return buildDbPro2Packet(
            byteArrayOf(
                0xA7.toByte(), 0x0A, 0x40,
                channel.ordinal.toByte(),
                band.index.toByte(),
                (freq and 0xFF).toByte(),
                ((freq shr 8) and 0xFF).toByte(),
                (gain and 0xFF).toByte(),
                ((gain shr 8) and 0xFF).toByte(),
                q.toByte()
            )
        )
    }

    // CallDeviceMode: 0-based (M1 = 0, M2 = 1 ...)
    override fun buildRecallModeFrame(modeIndex: Int): ByteArray =
        buildWriteSystemParam(SYS_CALL_MODE, (modeIndex - 1).coerceIn(0, 9))

    // SaveDeviceMode: 0-based
    override fun buildSaveModeFrame(modeIndex: Int): ByteArray =
        buildWriteSystemParam(SYS_SAVE_MODE, (modeIndex - 1).coerceIn(0, 9))
}
