package api.models

import kotlinx.serialization.Serializable

@Serializable
data class CipherResponse(
    val result: String,
    val message: String,
    val outputPath: String? = null,
    val warning: String? = null
)
