// Ekran testlerinin ortak parçaları: senaryolar.json'daki kayıtlarla model (iOS UI testleriyle aynı veri, an ve tohum)
// ve "etiketi şu sözle başlayan basılabilir öğe" eşleyicisi. EkranlarTest ve ErisilebilirlikTest kullanır.
package com.solvato.app

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import com.solvato.core.AppModel
import com.solvato.core.JSON
import com.solvato.core.TestScenario

/** senaryolar.json'daki kayıtlar, an ve tohumla model; doğru tuş/şık test etiketi alır */
internal fun scenarioModel(name: String, splash: Boolean = false): AppModel {
    val all = JSON.parse(TestScenario::class.java.classLoader!!.getResource("senaryolar.json")!!.readText())
    val sc = all["senaryolar"]!![name]!!
    val env = mapOf(
        TestScenario.storeKey to sc["store"]!!.serialized,
        TestScenario.nowKey to all["simdi"]!!.string!!,
        TestScenario.answersKey to "1",
    ) + (all["tohum"]?.int?.let { mapOf(TestScenario.seedKey to it.toString()) } ?: emptyMap())
    return TestScenario.from(env)!!.makeModel().also { it.showSplash = splash }
}

/** Etiketi (yazı ya da TalkBack adı) bu sözle başlayan basılabilir öğe (iOS "label BEGINSWITH") */
internal fun labeled(prefix: String) = hasClickAction() and SemanticsMatcher("“$prefix” ile başlar") { n ->
    val texts = n.config.getOrElseNullable(SemanticsProperties.Text) { null }.orEmpty().map { it.text } +
        n.config.getOrElseNullable(SemanticsProperties.ContentDescription) { null }.orEmpty()
    texts.any { it.startsWith(prefix) }
}
