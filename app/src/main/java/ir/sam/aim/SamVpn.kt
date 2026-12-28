package ir.sam.aim

import android.content.Intent
import android.net.VpnService
import android.os.ParcelFileDescriptor
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.*
import kotlin.concurrent.thread

class SamVpn : VpnService() {

    @Volatile private var running = false
    private var tun: ParcelFileDescriptor? = null
    private var out: FileOutputStream? = null
    private var pump: Thread? = null

    private class Flow(val sock: Socket) { var cseq = 0; var sseq = 0; var closed = false }

    private val flows = HashMap<Int, Flow>()
    private val udps = HashMap<Int, DatagramSocket>()

    override fun onStartCommand(i: Intent?, f: Int, s: Int): Int {
        if (running) return START_STICKY
        try {
            val b = Builder().setSession("SamAim").setMtu(1500)
                .addAddress("10.77.0.2", 32).addRoute("0.0.0.0", 0).addDnsServer("1.1.1.1")
            Engine.PKGS.forEach { runCatching { b.addAllowedApplication(it) } }
            val p = b.establish() ?: return START_STICKY
            tun = p
            out = FileOutputStream(p.fileDescriptor)
            running = true
            pump = thread(name = "samvpn") { loop(p) }
        } catch (e: Exception) { stopSelf() }
        return START_STICKY
    }

    private fun loop(p: ParcelFileDescriptor) {
        val ins = FileInputStream(p.fileDescriptor)
        val buf = ByteArray(32767)
        while (running) {
            val n = try { ins.read(buf) } catch (e: Exception) { break }
            if (n >= 20) runCatching { handle(buf, n) }
        }
    }

    private fun handle(b: ByteArray, n: Int) {
        if ((b[0].toInt() shr 4) != 4) return
        val proto = b[9].toInt() and 0xff
        val ihl = (b[0].toInt() and 0xf) * 4
        if (ihl < 20) return
        val total = u16(b, 2)
        if (total > n) return
        val src = i32(b, 12)
        val dst = i32(b, 16)
        val sp = u16(b, ihl)
        val dp = u16(b, ihl + 2)
        if (proto == 17) {
            val len = (total - ihl - 8).coerceAtLeast(0)
            udpOut(src, dst, sp, dp, b.copyOfRange(ihl + 8, ihl + 8 + len))
        } else if (proto == 6) {
            val doff = ((b[ihl + 12].toInt() shr 4) and 0xf) * 4
            val len = (total - ihl - doff).coerceAtLeast(0)
            tcpIn(src, dst, sp, dp, i32(b, ihl + 4), b[ihl + 13].toInt() and 0xff,
                if (len > 0) b.copyOfRange(ihl + doff, ihl + doff + len) else ByteArray(0))
        }
    }

    private fun udpOut(src: Int, dst: Int, sp: Int, dp: Int, data: ByteArray) {
        val key = (src * 31 + sp) xor (dst * 17 + dp)
        val s = udps.getOrPut(key) {
            val d = DatagramSocket()
            runCatching { protect(d) }
            thread(name = "udprx") {
                val rb = ByteArray(65535)
                while (running) {
                    val pk = DatagramPacket(rb, rb.size)
                    try { d.receive(pk) } catch (e: Exception) { break }
                    emit(17, dst, src, dp, sp, 0, 0, 0,
                        rb.copyOfRange(pk.offset, pk.offset + pk.length))
                }
            }
            d
        }
        runCatching {
            s.send(DatagramPacket(data, data.size, InetAddress.getByAddress(i2b(dst)), dp))
        }
    }

    private fun tcpIn(src: Int, dst: Int, sp: Int, dp: Int, seq: Int, fl: Int, data: ByteArray) {
        val key = (src * 31 + sp) xor (dst * 17 + dp)
        if (fl and 0x02 != 0) {
            val s = Socket()
            runCatching { protect(s) }
            val f = Flow(s).apply { cseq = seq + 1 }
            flows[key] = f
            thread(name = "tcpc") {
                try {
                    s.connect(InetSocketAddress(InetAddress.getByAddress(i2b(dst)), dp), 8000)
                    f.sseq = 1
                    emit(6, dst, src, dp, sp, f.sseq, f.cseq, 0x12, ByteArray(0))
                    val ins = s.getInputStream()
                    val rb = ByteArray(16384)
                    while (running && !f.closed) {
                        val r = ins.read(rb)
                        if (r < 0) break
                        emit(6, dst, src, dp, sp, f.sseq, f.cseq, 0x18, rb.copyOfRange(0, r))
                        f.sseq += r
                    }
                    emit(6, dst, src, dp, sp, f.sseq, f.cseq, 0x11, ByteArray(0))
                } catch (e: Exception) {
                    runCatching { emit(6, dst, src, dp, sp, f.sseq, f.cseq, 0x14, ByteArray(0)) }
                } finally {
                    f.closed = true
                    runCatching { s.close() }
                    flows.remove(key)
                }
            }
            return
        }
        val f = flows[key] ?: return
        f.cseq = seq + data.size
        if (data.isNotEmpty()) runCatching { f.sock.getOutputStream().write(data) }
        if (fl and 0x01 != 0) {
            f.closed = true
            runCatching { f.sock.close() }
            flows.remove(key)
            return
        }
        runCatching { emit(6, dst, src, dp, sp, f.sseq, f.cseq, 0x10, ByteArray(0)) }
    }

    private fun emit(proto: Int, src: Int, dst: Int, sp: Int, dp: Int,
                     seq: Int, ack: Int, flags: Int, payload: ByteArray) {
        val o = out ?: return
        val hl = if (proto == 6) 20 else 8
        val tot = 20 + hl + payload.size
        val p = ByteArray(tot)
        p[0] = 0x45; p[8] = 64; p[9] = proto.toByte()
        p[2] = (tot shr 8).toByte(); p[3] = tot.toByte()
        put32(p, 12, src); put32(p, 16, dst)
        val t = 20
        p[t] = (sp shr 8).toByte(); p[t + 1] = sp.toByte()
        p[t + 2] = (dp shr 8).toByte(); p[t + 3] = dp.toByte()
        if (proto == 6) {
            put32(p, t + 4, seq); put32(p, t + 8, ack)
            p[t + 12] = 0x50; p[t + 13] = flags.toByte()
        } else {
            p[t + 4] = ((payload.size + 8) shr 8).toByte()
            p[t + 5] = (payload.size + 8).toByte()
        }
        System.arraycopy(payload, 0, p, 20 + hl, payload.size)

        val ic = csum(p, 0, 20)
        p[10] = (ic shr 8).toByte(); p[11] = ic.toByte()

        val ph = ByteArray(12 + hl + payload.size)
        put32(ph, 0, src); put32(ph, 4, dst)
        ph[9] = proto.toByte()
        ph[10] = ((hl + payload.size) shr 8).toByte()
        ph[11] = (hl + payload.size).toByte()
        System.arraycopy(p, 20, ph, 12, hl + payload.size)
        val tc = csum(ph, 0, ph.size)
        val co = if (proto == 6) 16 else 6
        p[20 + co] = (tc shr 8).toByte(); p[20 + co + 1] = tc.toByte()

        runCatching { o.write(p) }
    }

    private fun csum(b: ByteArray, off: Int, len: Int): Int {
        var s = 0
        var i = off
        val e = off + len
        while (i + 1 < e) { s += u16(b, i); i += 2 }
        if (i < e) s += (b[i].toInt() and 0xff) shl 8
        while (s shr 16 != 0) s = (s and 0xffff) + (s shr 16)
        return s.inv() and 0xffff
    }

    private fun u16(b: ByteArray, i: Int) =
        ((b[i].toInt() and 0xff) shl 8) or (b[i + 1].toInt() and 0xff)

    private fun i32(b: ByteArray, i: Int) = (u16(b, i) shl 16) or u16(b, i + 2)

    private fun put32(b: ByteArray, i: Int, v: Int) {
        b[i] = (v shr 24).toByte(); b[i + 1] = (v shr 16).toByte()
        b[i + 2] = (v shr 8).toByte(); b[i + 3] = v.toByte()
    }

    private fun i2b(v: Int) = byteArrayOf(
        (v shr 24).toByte(), (v shr 16).toByte(), (v shr 8).toByte(), v.toByte())

    private fun closeAll() {
        running = false
        runCatching { pump?.join(300) }
        udps.values.forEach { runCatching { it.close() } }; udps.clear()
        flows.values.forEach { runCatching { it.sock.close() } }; flows.clear()
        runCatching { out?.close() }; out = null
        runCatching { tun?.close() }; tun = null
    }

    override fun onRevoke() { closeAll() }
    override fun onDestroy() { closeAll(); super.onDestroy() }
}
