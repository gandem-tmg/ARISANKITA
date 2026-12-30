package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ArisanMember
import com.example.data.DuesCategory

fun ArisanMember.effectiveRoleLabel(): String = when (committeeRole) {
    "ketua" -> "Ketua"
    "sekretaris" -> "Sekretaris"
    "bendahara" -> "Bendahara"
    else -> if (role == "pengurus") "Pengurus" else "Anggota"
}

fun ArisanMember.isCommitteeMember(): Boolean =
    role == "pengurus" || committeeRole in listOf("ketua", "sekretaris", "bendahara")

fun treasurerCategoryNames(
    member: ArisanMember,
    categories: List<DuesCategory>,
): List<String> {
    if (member.treasurerCategoryIds.isEmpty()) return emptyList()
    val byId = categories.associateBy { it.id }
    return member.treasurerCategoryIds.mapNotNull { id -> byId[id]?.name }
}

fun treasurersForCategory(
    members: List<ArisanMember>,
    categoryId: String,
): List<ArisanMember> = members.filter {
    it.committeeRole == "bendahara" && categoryId in it.treasurerCategoryIds
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CommitteeRoleEditor(
    committeeRole: String,
    selectedCategoryIds: List<String>,
    categories: List<DuesCategory>,
    onRoleChange: (role: String, committeeRole: String) -> Unit,
    onSelectedCategoriesChange: (List<String>) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Jabatan dalam Grup",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            listOf(
                Triple("", "anggota", "Anggota"),
                Triple("ketua", "pengurus", "Ketua"),
                Triple("sekretaris", "pengurus", "Sekretaris"),
                Triple("bendahara", "pengurus", "Bendahara"),
            ).forEach { (cRole, baseRole, label) ->
                val isSelected = if (cRole.isEmpty()) {
                    committeeRole.isEmpty()
                } else {
                    committeeRole == cRole
                }
                FilterChip(
                    selected = isSelected,
                    onClick = { onRoleChange(baseRole, cRole) },
                    label = { Text(label) },
                    modifier = Modifier.testTag("committee_role_chip_${cRole.ifEmpty { "anggota" }}")
                )
            }
        }

        if (committeeRole == "bendahara") {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Tugas Bendahara (sesuai jenis iuran)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = "Bisa pilih lebih dari satu jenis iuran, dan boleh menunjuk lebih dari satu orang bendahara.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                    )
                    if (categories.isEmpty()) {
                        Text(
                            text = "Belum ada jenis iuran. Tambahkan di Catatan Iuran atau Panel Pengurus terlebih dahulu.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            categories.forEach { cat ->
                                val checked = cat.id in selectedCategoryIds
                                FilterChip(
                                    selected = checked,
                                    onClick = {
                                        val next = if (checked) {
                                            selectedCategoryIds - cat.id
                                        } else {
                                            (selectedCategoryIds + cat.id).distinct()
                                        }
                                        onSelectedCategoriesChange(next)
                                    },
                                    label = { Text(cat.name) },
                                    modifier = Modifier.testTag("treasurer_cat_chip_${cat.id}")
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
