package com.metrolist.shared.settings.catalog

data class CatalogContext(
    val values: Map<String, Any?> = emptyMap(),
)

fun interface CatalogTextResolver {
    fun resolve(textKey: String): String
}

class SettingBinding<T>(
    val read: () -> T,
    val write: (T) -> Unit,
)

enum class SettingKind { SWITCH, ACTION, NAVIGATION, CHOICE, SLIDER, CUSTOM }

data class SettingOption(
    val id: String,
    val textKey: String,
)

data class SettingRange(
    val min: Float,
    val max: Float,
    val step: Float = 1f,
) {
    init {
        require(min <= max) { "range minimum must not exceed maximum" }
        require(step > 0f) { "range step must be positive" }
    }
}

data class CatalogSetting(
    val id: String,
    val textKey: String,
    val kind: SettingKind,
    val descriptionKey: String? = null,
    val keywords: List<String> = emptyList(),
    val route: String? = null,
    val iconToken: String? = null,
    val binding: SettingBinding<*>? = null,
    val action: (() -> Unit)? = null,
    val options: List<SettingOption> = emptyList(),
    val range: SettingRange? = null,
    val visibleWhen: (CatalogContext) -> Boolean = { true },
    val enabledWhen: (CatalogContext) -> Boolean = { true },
    val searchableText: String = textKey,
) {
    fun resolvedText(resolver: CatalogTextResolver): String = resolver.resolve(textKey)

    fun resolvedDescription(resolver: CatalogTextResolver): String? = descriptionKey?.let(resolver::resolve)
}

data class SettingsGroup(
    val id: String,
    val textKey: String,
    val settings: List<CatalogSetting>,
)

data class SettingsPage(
    val id: String,
    val textKey: String,
    val groups: List<SettingsGroup>,
)

data class SettingSearchResult(
    val pageId: String,
    val groupId: String,
    val setting: CatalogSetting,
)

class SettingsCatalogBuilder {
    private val pages = mutableListOf<SettingsPage>()

    fun page(
        id: String,
        textKey: String,
        block: SettingsPageBuilder.() -> Unit,
    ) {
        pages += SettingsPageBuilder(id, textKey).apply(block).build()
    }

    fun build(): SettingsCatalog = SettingsCatalog(pages.toList()).also { it.validate() }
}

class SettingsPageBuilder internal constructor(
    private val id: String,
    private val textKey: String,
) {
    private val groups = mutableListOf<SettingsGroup>()

    fun group(
        id: String,
        textKey: String,
        block: SettingsGroupBuilder.() -> Unit,
    ) {
        groups += SettingsGroupBuilder(id, textKey).apply(block).build()
    }

    internal fun build() = SettingsPage(id, textKey, groups.toList())
}

class SettingsGroupBuilder internal constructor(
    private val id: String,
    private val textKey: String,
) {
    private val settings = mutableListOf<CatalogSetting>()

    fun setting(
        id: String,
        textKey: String,
        kind: SettingKind,
        block: CatalogSettingBuilder.() -> Unit = {},
    ) {
        settings += CatalogSettingBuilder(id, textKey, kind).apply(block).build()
    }

    fun switch(
        id: String,
        textKey: String,
        block: CatalogSettingBuilder.() -> Unit = {},
    ) = setting(id, textKey, SettingKind.SWITCH, block)

    fun action(
        id: String,
        textKey: String,
        block: CatalogSettingBuilder.() -> Unit = {},
    ) = setting(id, textKey, SettingKind.ACTION, block)

    fun navigation(
        id: String,
        textKey: String,
        block: CatalogSettingBuilder.() -> Unit = {
        },
    ) = setting(id, textKey, SettingKind.NAVIGATION, block)

    fun choice(
        id: String,
        textKey: String,
        block: CatalogSettingBuilder.() -> Unit = {},
    ) = setting(id, textKey, SettingKind.CHOICE, block)

    fun slider(
        id: String,
        textKey: String,
        block: CatalogSettingBuilder.() -> Unit = {},
    ) = setting(id, textKey, SettingKind.SLIDER, block)

    fun custom(
        id: String,
        textKey: String,
        block: CatalogSettingBuilder.() -> Unit = {},
    ) = setting(id, textKey, SettingKind.CUSTOM, block)

    internal fun build() = SettingsGroup(id, textKey, settings.toList())
}

class CatalogSettingBuilder internal constructor(
    private val id: String,
    private val textKey: String,
    private val kind: SettingKind,
) {
    private var descriptionKey: String? = null
    private var keywords = emptyList<String>()
    private var route: String? = null
    private var iconToken: String? = null
    private var binding: SettingBinding<*>? = null
    private var action: (() -> Unit)? = null
    private var options = emptyList<SettingOption>()
    private var range: SettingRange? = null
    private var visibleWhen: (CatalogContext) -> Boolean = { true }
    private var enabledWhen: (CatalogContext) -> Boolean = { true }
    private var searchableText = textKey

    fun description(textKey: String) {
        descriptionKey = textKey
    }

    fun keywords(vararg values: String) {
        keywords = values.toList()
    }

    fun route(value: String) {
        route = value
    }

    fun icon(token: String) {
        iconToken = token
    }

    fun action(block: () -> Unit) {
        action = block
    }

    fun <T> bind(
        read: () -> T,
        write: (T) -> Unit,
    ) {
        binding = SettingBinding(read, write)
    }

    fun boundBoolean(
        read: () -> Boolean,
        write: (Boolean) -> Unit,
    ) = bind(read, write)

    fun boundString(
        read: () -> String,
        write: (String) -> Unit,
    ) = bind(read, write)

    fun boundFloat(
        read: () -> Float,
        write: (Float) -> Unit,
    ) = bind(read, write)

    fun options(value: List<SettingOption>) {
        options = value.toList()
    }

    fun option(
        id: String,
        textKey: String,
    ) {
        options = options + SettingOption(id, textKey)
    }

    fun range(
        min: Float,
        max: Float,
        step: Float = 1f,
    ) {
        range = SettingRange(min, max, step)
    }

    fun visibleWhen(condition: (CatalogContext) -> Boolean) {
        visibleWhen = condition
    }

    fun enabledWhen(condition: (CatalogContext) -> Boolean) {
        enabledWhen = condition
    }

    fun searchableAs(text: String) {
        searchableText = text
    }

    internal fun build() =
        CatalogSetting(
            id,
            textKey,
            kind,
            descriptionKey,
            keywords,
            route,
            iconToken,
            binding,
            action,
            options,
            range,
            visibleWhen,
            enabledWhen,
            searchableText,
        )
}

data class SettingsCatalog(
    val pages: List<SettingsPage>,
) {
    fun validate() {
        val ids = mutableListOf<String>()
        ids += pages.map { it.id }
        requireUnique("page", pages.map { it.id })
        pages.forEach { page ->
            requireUnique("group", page.groups.map { it.id })
            ids += page.groups.map { it.id }
            page.groups.forEach {
                requireUnique("setting", it.settings.map { setting -> setting.id })
                ids += it.settings.map { setting -> setting.id }
            }
        }
        requireUnique("catalog", ids)
    }

    fun flattened(): List<SettingSearchResult> =
        pages.flatMap { page -> page.groups.flatMap { group -> group.settings.map { SettingSearchResult(page.id, group.id, it) } } }

    fun visible(context: CatalogContext = CatalogContext()): List<SettingSearchResult> =
        flattened().filter { it.setting.visibleWhen(context) }

    fun search(
        query: String,
        context: CatalogContext = CatalogContext(),
    ): List<SettingSearchResult> {
        val needle = query.trim().lowercase()
        if (needle.isEmpty()) return visible(context)
        return visible(context).filter { result ->
            listOf(result.pageId, result.groupId, result.setting.id, result.setting.textKey, result.setting.searchableText)
                .plus(result.setting.descriptionKey.orEmpty())
                .plus(result.setting.keywords)
                .any { it.lowercase().contains(needle) }
        }
    }
}

fun settingsCatalog(block: SettingsCatalogBuilder.() -> Unit): SettingsCatalog = SettingsCatalogBuilder().apply(block).build()

private fun requireUnique(
    kind: String,
    ids: List<String>,
) {
    require(ids.all(String::isNotBlank)) { "$kind IDs must not be blank" }
    require(ids.size == ids.toSet().size) { "duplicate $kind ID" }
}
