// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.download

import de.froehlichmedia.adaptkey.language.Language

/**
 * D-680: every internet address this app knows. The app cannot open any of them itself, as it has no internet permission; it hands
 * them to the browser. `DownloadSourcesTest` fails if an address appears anywhere else in the source code.
 */
object DownloadSources {
    
    /**
     * A file to download.
     *
     * @property url an address without parameters whose contents never change, if [sha256] is given
     * @property sha256 the checksum in lower-case hexadecimal digits, or null for a pack whose author revises it independently of
     *           the app's releases
     */
    data class Download(val url: String, val sha256: String?) {
        
        /**
         * @param actual the checksum of the file at hand
         * @return whether it is the expected file; always true if no checksum is known
         */
        fun matches(actual: String): Boolean = sha256 == null || sha256 == actual
    }
    
    /**
     * The commit all language packs are downloaded from. With `main` instead, each pack update would break the checksums of all
     * older app versions. Maintained by `dictionaries/pack_checksum.py`; the commit must stay in the history of `main` for good.
     */
    private const val PACK_COMMIT = "670c628f6be6273810d7d83460d58b2037245e6d"
    
    private fun pack(code: String, sha256: String) = Download(
        "https://raw.githubusercontent.com/m-froehlich/adaptkey/$PACK_COMMIT/language-packs/adaptkey-lang-$code.zip", sha256
    )
    
    /** The language packs. The checksums are written by `dictionaries/pack_checksum.py`. */
    val PACKS: Map<Language, Download> = mapOf(
        Language.GERMAN to pack("de", "c0915e020bcdecfbfc44b298797bc53ac59cc1748469dc4a762e530004238ad0"),
        Language.GREEK to pack("el", "052f4c86518e374589d2472ff9c98b3f330b77c865a5879f6aa06cd790097498"),
        Language.FRENCH to pack("fr", "6614bff148e91907d70cd56816466ea5eb1165c7d6c8fe227c59c01e46529ebe"),
        Language.SPANISH to pack("es", "d1995f984d0ebdc965cf3d3bee075c079115fc9d29a277c710a0666d31468955"),
        Language.PORTUGUESE to pack("pt", "1b15346b3ac8396d9c75f77ce17f6472375b5f7b44aa6cf65feba07c59375e4e"),
        Language.ITALIAN to pack("it", "9c83c6c1b5b8ea9d46998492645429c380079e1c70699b0a08fd4e7e6cc89bb4"),
        Language.DUTCH to pack("nl", "166c6604d0ec04464256d75507efc4cc529a402a92fb822a5784f8505ad3ae1b"),
        Language.POLISH to pack("pl", "e040cba6cc451bfffe3e9a61a9e822deac627f0840bdc3f64c9853d16d12c0e6"),
        Language.TURKISH to pack("tr", "de8e825fedbf08eb40833244e998cf025276a92479c9654b2ed6ed2a1780ea2f"),
        Language.SWEDISH to pack("sv", "af152537657a029f32a6a9db4b683050c4176ab7cb2c46e12ed9c366359428bf"),
        Language.NORWEGIAN to pack("nb", "8f9cb47d96b137ee82863cb1663dcb8ce6b01dd253d966bc5c1df156540dc491"),
        Language.DANISH to pack("da", "5ac032a77392673c44a4d0edb385a332de341514466c5b1dddb7c464a81daa3c"),
        Language.FINNISH to pack("fi", "f12bc64c99325dde66eba7afdec65d77d521d41862acd87436a2f1ff63409fab"),
        Language.CZECH to pack("cs", "9dc64937acb5795ab740fb8d3a73fc44b820571cffa45b3a12c2a37ee7d19b89"),
        Language.SLOVAK to pack("sk", "e9b68e2646eb028d7d78896d9d5f145b4181e69c8eae2fc120d7236394207b94"),
        Language.HUNGARIAN to pack("hu", "b1e195bf68f7fa5795e02519d955198e645adbfdafc0bf521767e1c055582a50"),
        Language.ROMANIAN to pack("ro", "741bd8808ba9d4c9cc156c8a55c324a3273303019ce434411d4a6590ac973277"),
        Language.CROATIAN to pack("hr", "85ff4850c710bc9cd57efec07bbf39a682980dd08638a35b5e58c2d9eb5ca9bc"),
        Language.BOSNIAN to pack("bs", "a1dbac6a49d8b54b9472c2e22ecf0f97d6dee4db659cac0e3d06ba209985ec18"),
        Language.ESTONIAN to pack("et", "62ea49178bf879f4e7ff2cd88185b1981ba214553417aac5a8814215644b5ef9"),
        Language.LATVIAN to pack("lv", "46e1ee332a03875c8a13a503fc781a21c1984932cd38f56c69b200fe55ae6e07"),
        Language.LITHUANIAN to pack("lt", "ded97192ab0dc84bbd4046eecdc27d12c9b1d4a05ee8aa1e34c3baa59aaef098"),
        Language.MALAY to pack("ms", "bc4c02ab8ca1937ae9eab8b42cd7439f59728bffbb1c4496c11b5a4d4136005c"),
        Language.INDONESIAN to pack("id", "effe85862e1aa72cfb9ea788b9c94ec4fd39f574abb8976ee77c62020e0e757b"),
        Language.SWAHILI to pack("sw", "d5a4907dda1bd2681471eaba66bd153ab27999b5a1caed0b6398baeb2ef961df"),
        Language.TAGALOG to pack("tl", "823421f2ffbcbdecc659db3226ebc7341c5c4c645089553bae575d6a6f0f4a5a"),
        Language.SERBIAN to pack("sr", "ca30f47c18a51e0e126b9ce0c2ed2986b3712f5eeb2d262d4d61c70a536ab2e2"),
        Language.RUSSIAN to pack("ru", "5cb34c6b2d3f980245b9fa1ac766c56a005c855b0c6f57977d7468a8b09dcc9c"),
        Language.UKRAINIAN to pack("uk", "6a3c47e55a15ae5f5888766a7526c90e606b47b5025a31ca8d2a3bf01017f040"),
        Language.AZERBAIJANI to pack("az", "895be95b18cb74e8e5f129805f8c50a45ad0acbc716b166d80f6ae5093bf679b"),
        Language.UZBEK to pack("uz", "517f9625c475de88932f10e6ff3d7d01a403768ca29f704aa4fef67e61054a6e")
    )
    
    /** The mini-LLM: Qwen3-0.6B-Base as Q4_K_M GGUF (Apache-2.0) in the conversion by mradermacher, 396,704,960 bytes. */
    val MODEL = Download(
        "https://huggingface.co/mradermacher/Qwen3-0.6B-Base-GGUF/resolve/b8b11a6dbbb14c739e25018f3f77abac860c28f4/Qwen3-0.6B-Base.Q4_K_M.gguf",
        "1c728e4fe4abb28cde33b59cd66396e62b2ef755f53db44cdb54e9655b863782"
    )
    
    /** The page with the form for sharing words (D-693), not a download. */
    const val WORD_DONATION_FORM = "https://github.com/m-froehlich/adaptkey/issues/new"
    
    /** The page of Fetchling, the optional download bridge (D-679), not a download. */
    const val FETCHLING_PAGE = "https://f-droid.org/packages/de.froehlichmedia.fetchling/"
}
