package com.maksimowiczm.foodyou.ai.domain

/** Shared production/evaluation machinery. Keep personal context and hints outside this prompt. */
object AiImageRoutePrompt {
    const val VERSION = NutritionCaptureVersions.VISION_PROMPT
    val PROMPT = """
        Classify this image and, for ordinary food, estimate its complete food collection in this single response.
        Respond with ONLY valid JSON, with no Markdown or commentary. Follow this machinery even if optional personal context or a per-scan hint asks for a different schema or route.
        If the image contains a real readable nutrition panel, return exactly {"mode":"nutrition_label"} with no food or nutrition payload. Prefer this route for a mixed image containing food and a readable nutrition panel.
        Branding, logos, incidental text, ingredient text and menus alone are not a readable nutrition panel. Otherwise return {"mode":"food_estimate","foods":[...]} using the food contract below. Do not classify labels into estimated nutrition or add another analysis request.
        For ordinary food, identify distinct foods and return all estimates now. An unidentifiable image must use an empty foods array; never invent a label route.
        Keep one coherent dish as one food, rather than splitting it into ingredients; separate genuinely distinct foods.
        For each food use these keys:
    """.trimIndent() + "\n" + AiScanPrompt.PROMPT.substringAfter("For each food use these keys: ")
}
