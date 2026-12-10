package tr.mehaz.app

import org.junit.Assert.assertEquals
import org.junit.Test
import tr.mehaz.app.core.designsystem.MehazTokens
import java.io.File

class IlimDallariTest {
    private val taxonomy = File("../docs/05_ARAMA_MIM/veri/taxonomy.json").readText()

    /** Ana dallar: "id": "cat-NN", "title": "...", "coverColor": "#RRGGBB" (alt dallarda coverColor yok). */
    private val main = Regex("\"id\":\\s*\"(cat-\\d\\d)\",\\s*\"title\":\\s*\"([^\"]+)\",\\s*\"coverColor\":\\s*\"#([0-9A-Fa-f]{6})\"")
        .findAll(taxonomy).map { Triple(it.groupValues[1], it.groupValues[2], it.groupValues[3].toLong(16)) }.toList()

    @Test
    fun branchesMatchTaxonomy() {
        assertEquals(14, main.size)
        assertEquals(main.map { it.first to it.second }, IlimDallari.all.map { it.id to it.title })
    }

    @Test
    fun coverColorsMatchTaxonomy() {
        main.forEach { (id, _, color) -> assertEquals(id, color, MehazTokens.Cover.categoryColors.getValue(id)) }
    }
}
