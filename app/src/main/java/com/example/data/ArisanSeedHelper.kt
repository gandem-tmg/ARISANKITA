package com.example.data

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ArisanSeedHelper {
    suspend fun seedStarterContent(
        db: FirebaseFirestore,
        workspaceId: String,
        ownerId: String,
        ownerName: String,
        arisanAmount: Long,
    ) {
        val wsRef = db.collection("workspaces").document(workspaceId)
        val memberUids = listOf(ownerId)
        val dateLabel = SimpleDateFormat("d MMM yyyy", Locale.forLanguageTag("id-ID")).format(Date())
        val period = SimpleDateFormat("MMM yyyy", Locale.forLanguageTag("id-ID")).format(Date())
        val batch = db.batch()

        val members = listOf(
            Triple(ownerName, "Ketua / Pengurus", "pengurus"),
            Triple("Ibu Dewi Lestari", "Blok A-04", "anggota"),
            Triple("Pak Bambang Wijaya", "Blok B-02", "anggota"),
            Triple("Ibu Siti Rahma", "Blok A-11", "anggota"),
            Triple("Pak Hendra Gunawan", "Blok C-07", "anggota"),
            Triple("Ibu Ratna Sari", "Blok B-09", "anggota"),
        )
        val memberRefs = members.mapIndexed { idx, (name, label, role) ->
            val ref = wsRef.collection("members").document()
            batch.set(
                ref,
                mapOf(
                    "ownerId" to ownerId,
                    "memberUids" to memberUids,
                    "name" to name.take(80),
                    "contactLabel" to label,
                    "role" to role,
                    "slotNumber" to (idx + 1).toLong(),
                    "winCount" to 0L,
                    "wonCurrentCycle" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            ref.id to name
        }

        // Dues categories: Arisan, Dana Sosial, Dana Kas
        val catArisanRef = wsRef.collection("dues_categories").document()
        batch.set(
            catArisanRef,
            mapOf(
                "ownerId" to ownerId,
                "memberUids" to memberUids,
                "name" to "Iuran Arisan Utama",
                "defaultAmount" to arisanAmount,
                "mandatory" to true,
                "categoryType" to "arisan",
                "description" to "Iuran rutin setiap putaran pertemuan arisan.",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        )
        val catSosialRef = wsRef.collection("dues_categories").document()
        batch.set(
            catSosialRef,
            mapOf(
                "ownerId" to ownerId,
                "memberUids" to memberUids,
                "name" to "Dana Sosial",
                "defaultAmount" to 25_000L,
                "mandatory" to true,
                "categoryType" to "sosial",
                "description" to "Dana santunan & bantuan sosial bagi anggota yang membutuhkan.",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        )
        val catKasRef = wsRef.collection("dues_categories").document()
        batch.set(
            catKasRef,
            mapOf(
                "ownerId" to ownerId,
                "memberUids" to memberUids,
                "name" to "Dana Kas & Konsumsi",
                "defaultAmount" to 20_000L,
                "mandatory" to true,
                "categoryType" to "kas",
                "description" to "Biaya konsumsi pertemuan rutin & operasional grup.",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        )

        // Initial dues payments for first 3 members
        memberRefs.take(3).forEach { (mId, mName) ->
            val pRef = wsRef.collection("dues_payments").document("${mId}_${catArisanRef.id}")
            batch.set(
                pRef,
                mapOf(
                    "ownerId" to ownerId,
                    "memberUids" to memberUids,
                    "memberId" to mId,
                    "memberName" to mName.take(80),
                    "categoryId" to catArisanRef.id,
                    "categoryName" to "Iuran Arisan Utama",
                    "period" to period,
                    "amount" to arisanAmount,
                    "status" to "lunas",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
        }

        // Transparent starter transactions
        val txs = listOf(
            listOf("pemasukan", "Iuran Arisan Utama", "Setoran awal 3 anggota ($period)", arisanAmount * 3),
            listOf("pemasukan", "Dana Sosial", "Saldo awal dana sosial", 250_000L),
            listOf("pemasukan", "Dana Kas & Konsumsi", "Saldo kas bulan lalu", 180_000L),
            listOf("pengeluaran", "Dana Kas & Konsumsi", "Snack & minuman pertemuan rutin", 95_000L),
        )
        txs.forEach { tx ->
            batch.set(
                wsRef.collection("transactions").document(),
                mapOf(
                    "ownerId" to ownerId,
                    "memberUids" to memberUids,
                    "txType" to tx[0],
                    "categoryName" to tx[1],
                    "description" to tx[2],
                    "amount" to tx[3],
                    "recordedByName" to ownerName,
                    "dateLabel" to dateLabel,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
        }

        // Welcome announcement
        batch.set(
            wsRef.collection("announcements").document(),
            mapOf(
                "ownerId" to ownerId,
                "memberUids" to memberUids,
                "title" to "Selamat Datang di ArisanKita!",
                "body" to "Jadwal pertemuan & kocokan undian bulan ini akan dilaksanakan sesuai jadwal grup. Seluruh catatan iuran dan laporan keuangan dapat dipantau secara transparan di sini.",
                "priority" to "penting",
                "authorName" to ownerName,
                "dateLabel" to dateLabel,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        )

        // Starter gallery documentation using bundled drawables
        batch.set(
            wsRef.collection("gallery_items").document(),
            mapOf(
                "ownerId" to ownerId,
                "memberUids" to memberUids,
                "title" to "Pertemuan Rutin & Kocokan",
                "caption" to "Suasana hangat silaturahmi sambil menikmati kue tradisional dan kocokan arisan.",
                "presetKey" to "gallery_1",
                "dateLabel" to dateLabel,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        )
        batch.set(
            wsRef.collection("gallery_items").document(),
            mapOf(
                "ownerId" to ownerId,
                "memberUids" to memberUids,
                "title" to "Syukuran & Kebersamaan Warga",
                "caption" to "Perayaan penutupan putaran sebelumnya dengan makan bersama di balai warga.",
                "presetKey" to "gallery_2",
                "dateLabel" to dateLabel,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        )

        // Starter custom menu created by pengurus
        batch.set(
            wsRef.collection("custom_menus").document(),
            mapOf(
                "ownerId" to ownerId,
                "memberUids" to memberUids,
                "title" to "Tata Tertib Arisan",
                "subtitle" to "Kesepakatan bersama anggota",
                "content" to "1. Pembayaran iuran arisan, dana sosial, dan dana kas paling lambat 2 hari sebelum pertemuan.\n2. Kocokan undian dilakukan secara terbuka di depan anggota.\n3. Bagi anggota yang berhalangan hadir tetap dapat mengikuti hasil undian & laporan keuangan lewat aplikasi.",
                "iconKey" to "rule",
                "menuType" to "aturan",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        )

        batch.commit().await()
    }
}
