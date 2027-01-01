// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.backup

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * D-733: Android's own backup must take nothing into the cloud, whereas the direct transfer to a new device takes everything. A storage
 * area missing in the rules would be backed up, so each file has to name all of them.
 */
class AndroidBackupRulesTest {
    
    private val mainDir: File = listOf(File("src/main"), File("app/src/main")).first { it.exists() }
    
    private val domains = setOf(
        "root", "file", "database", "sharedpref", "external", "device_root", "device_file", "device_database", "device_sharedpref"
    )
    
    private fun root(path: String): Element = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File(mainDir, path)).documentElement
    
    private fun children(parent: Element): List<Element> = (0 until parent.childNodes.length).mapNotNull { parent.childNodes.item(it) as? Element }
    
    private fun assertRules(parent: Element, tag: String, requireFlags: String = "") {
        val rules = children(parent)
        assertEquals(domains, rules.map { it.getAttribute("domain") }.toSet())
        assertEquals(setOf(Triple(tag, ".", requireFlags)), rules.map { Triple(it.tagName, it.getAttribute("path"), it.getAttribute("requireFlags")) }.toSet())
    }
    
    @Test
    fun `from Android 12 nothing goes into the cloud and everything into the direct transfer`() {
        val sections = children(root("res/xml/data_extraction_rules.xml")).associateBy { it.tagName }
        assertEquals(setOf("cloud-backup", "device-transfer"), sections.keys)
        assertRules(sections.getValue("cloud-backup"), "exclude")
        assertRules(sections.getValue("device-transfer"), "include")
    }
    
    @Test
    fun `on Android 9 to 11 everything needs the direct transfer`() {
        assertRules(root("res/xml-v28/backup_rules.xml"), "include", "deviceToDeviceTransfer")
    }
    
    @Test
    fun `on Android 8 nothing is backed up at all`() {
        assertRules(root("res/xml/backup_rules.xml"), "exclude")
    }
    
    @Test
    fun `the manifest uses both rule files`() {
        val application = root("AndroidManifest.xml").getElementsByTagName("application").item(0) as Element
        assertEquals("true", application.getAttribute("android:allowBackup"))
        assertEquals("@xml/data_extraction_rules", application.getAttribute("android:dataExtractionRules"))
        assertEquals("@xml/backup_rules", application.getAttribute("android:fullBackupContent"))
    }
}
