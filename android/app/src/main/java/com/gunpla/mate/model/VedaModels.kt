package com.gunpla.mate.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class DiscoverBrandRef(
    val id: String? = null,
    val name: String = ""
)

@Serializable
data class DiscoverProductLineRef(
    val id: String? = null,
    val name: String = "",
    val scale: String? = null,
    @SerialName("short_name") val shortName: String? = null,
    val brand: DiscoverBrandRef? = null
)

@Serializable
data class DiscoverSeriesRef(
    val name: String = ""
)

@Serializable
data class DiscoverKitSummary(
    val id: String,
    val name: String,
    val series: DiscoverSeriesRef? = null,
    val barcode: String? = null,
    @SerialName("p_bandai") val pBandai: Boolean = false,
    @SerialName("gundam_base") val gundamBase: Boolean = false,
    @SerialName("option_parts") val optionParts: Boolean = false,
    @SerialName("release_date") val releaseDate: String? = null,
    @SerialName("like_count") val likeCount: Int = 0,
    @SerialName("box_art_url") val boxArtUrl: String? = null,
    @SerialName("cover_image_url") val coverImageUrl: String? = null,
    @SerialName("total_parts_count") val totalPartsCount: Int = 0,
    @SerialName("product_line") val productLine: DiscoverProductLineRef? = null
)

@Serializable
data class DiscoverKitsResponse(
    val items: List<DiscoverKitSummary> = emptyList(),
    @SerialName("total_count") val totalCount: Int = 0
)

@Serializable
data class KitDetail(
    val id: String,
    val name: String,
    val slug: String? = null,
    @SerialName("release_date") val releaseDate: String? = null,
    @SerialName("cover_image_url") val coverImageUrl: String? = null,
    @SerialName("box_art_url") val boxArtUrl: String? = null,
    @SerialName("total_parts_count") val totalPartsCount: Int = 0,
    @SerialName("total_pieces_count") val totalPiecesCount: Int = 0,
    @SerialName("runner_count") val runnerCount: Int = 0,
    @SerialName("section_count") val sectionCount: Int = 0,
    @SerialName("product_line") val productLine: DiscoverProductLineRef? = null,
    val series: DiscoverSeriesRef? = null
)

@Serializable
data class KitSourceAsset(
    val id: String,
    @SerialName("kit_id") val kitId: String,
    @SerialName("asset_kind") val assetKind: String = "",
    val bucket: String = "kit-images",
    val path: String = "",
    val width: Int? = null,
    val height: Int? = null,
    @SerialName("page_number") val pageNumber: Int? = null,
    @SerialName("display_order") val displayOrder: Int = 0
)

data class KitManualPage(
    val id: String,
    val kitId: String,
    val bucket: String,
    val path: String,
    val width: Int?,
    val height: Int?,
    val pageNumber: Int?,
    val displayOrder: Int,
    val url: String,
    val thumbnailUrl: String
)

@Serializable
data class KitRunner(
    val id: String,
    @SerialName("kit_id") val kitId: String = "",
    val kind: String = "runner",
    val label: String = "",
    val color: String? = null,
    val material: String? = null,
    val copies: Int? = null,
    @SerialName("image_path") val imagePath: String? = null,
    @SerialName("full_image_path") val fullImagePath: String? = null,
    @SerialName("image_width") val imageWidth: Int? = null,
    @SerialName("image_height") val imageHeight: Int? = null
)

@Serializable
data class KitRunnerRegion(
    val x: Float = 0f,
    val y: Float = 0f,
    val w: Float = 0f,
    val h: Float = 0f,
    val number: String = ""
)

@Serializable
data class KitSectionPart(
    val id: String,
    val label: String = "",
    val note: String? = null,
    val source: String? = null,
    val quantity: Int = 1,
    @SerialName("runner_id") val runnerId: String? = null,
    @SerialName("section_id") val sectionId: String = "",
    @SerialName("runner_regions") val runnerRegions: List<KitRunnerRegion> = emptyList(),
    @SerialName("preview_image_path") val previewImagePath: String? = null
)

@Serializable
data class KitSection(
    val id: String,
    val name: String = "",
    val icon: String? = null,
    @SerialName("display_order") val displayOrder: Int? = null,
    val parts: List<KitSectionPart> = emptyList()
)

@Serializable
data class KitStructure(
    val runners: List<KitRunner> = emptyList(),
    val sections: List<KitSection> = emptyList(),
    @SerialName("leftover_parts") val leftoverParts: List<KitSectionPart> = emptyList()
)

@Serializable
data class ManualStepRegion(
    val x: Float = 0f,
    val y: Float = 0f,
    val w: Float = 0f,
    val h: Float = 0f
)

@Serializable
data class KitManualPartRef(
    val id: String = "",
    val number: String = "",
    val quantity: Int = 1,
    @SerialName("runner_id") val runnerId: String? = null,
    @SerialName("kit_part_id") val kitPartId: String? = null
)

@Serializable
data class KitManualStep(
    val id: String,
    @SerialName("kit_id") val kitId: String = "",
    @SerialName("step_number") val stepNumber: Int? = null,
    @SerialName("section_id") val sectionId: String? = null,
    @SerialName("manual_section_name") val manualSectionName: String? = null,
    @SerialName("page_number") val pageNumber: Int? = null,
    val region: ManualStepRegion? = null,
    @SerialName("image_url") val imageUrl: String? = null,
    @SerialName("source_image_url") val sourceImageUrl: String? = null,
    @SerialName("part_ids") val partIds: List<String>? = null,
    @SerialName("manual_parts") val manualParts: List<KitManualPartRef>? = null,
    val note: String? = null
)

@Serializable
data class AnonymousAuthUser(
    val id: String = ""
)

@Serializable
data class AnonymousAuthSession(
    @SerialName("access_token") val accessToken: String = "",
    val user: AnonymousAuthUser? = null
)

data class ResolvedPartItem(
    val part: KitSectionPart,
    val runnerLabel: String,
    val displayCode: String,
    val quantity: Int,
    val sectionName: String
)

data class RunnerShortcutChip(
    val runnerId: String,
    val runnerLabel: String,
    val count: Int,
    val uncutCount: Int
)

data class RunnerStats(
    val runnerId: String,
    val total: Int,
    val cut: Int,
    val remaining: Int
)

data class SectionStats(
    val sectionId: String,
    val total: Int,
    val cut: Int,
    val remaining: Int
)

@Serializable
data class KitBuildRecord(
    val kitId: String,
    val kitName: String = "",
    val lineShortName: String = "",
    val coverUrl: String = "",
    val totalParts: Int = 0,
    val totalSteps: Int = 0,
    val totalPages: Int = 0,
    val cutPartIds: List<String> = emptyList(),
    val currentStepIndex: Int = 0,
    val currentPageIndex: Int = 0,
    val currentSectionId: String = "",
    val elapsedSeconds: Int = 0,
    val lastOpenedAt: Long = 0L
)

@Serializable
data class AppSettings(
    val isDarkMode: Boolean = false,
    val isLeftHanded: Boolean = false,
    val autoKeepScreenOn: Boolean = true,
    val hapticsEnabled: Boolean = true
)
