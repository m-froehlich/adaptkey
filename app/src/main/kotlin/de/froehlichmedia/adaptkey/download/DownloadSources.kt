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
    private const val PACK_COMMIT = "2ef1d485eb39ebc03e90d59a0f564f9ba94cb3cc"
    
    private fun pack(code: String, sha256: String) = Download(
        "https://raw.githubusercontent.com/m-froehlich/adaptkey/$PACK_COMMIT/language-packs/adaptkey-lang-$code.zip", sha256
    )
    
    /** The language packs. The checksums are written by `dictionaries/pack_checksum.py`. */
    val PACKS: Map<Language, Download> = mapOf(
        Language.GERMAN to pack("de", "4513427c8062344f8568477c52524a0c0bacaa43dd619a009be2e896b4235664"),
        Language.GREEK to pack("el", "65a7f62ba5e731df03ae4fbdb8c3f39915888602c2c5b76422d43db027981992"),
        Language.FRENCH to pack("fr", "707dbb46e3505fab6cdfb31ba16b15cf51910444672be5e32f0776a696dcc09c"),
        Language.SPANISH to pack("es", "e5856f3e808208cc2ab0a80316089b20e1f0a0d2580c72dd6f2cf3ecfc1638fc"),
        Language.PORTUGUESE to pack("pt", "4b23b14b9b32ec317b5978f8fc1a32838805add494ff223c7da01925cfcdf504"),
        Language.ITALIAN to pack("it", "e15fa6795bf2e10fcb0e27f32c2d11cedacc41de6692dae997f40dec55ff5f78"),
        Language.DUTCH to pack("nl", "aba2eca4bfc1605cfb87d8db58d0862171f610b65708a62066c31a5371793439"),
        Language.POLISH to pack("pl", "b554bdaf0c62b7ea30edd8c9370c7df39f7a7a5c872cc1a7de45175898720ac4"),
        Language.TURKISH to pack("tr", "9a5af052de724c66c21fb7d01aa70f25b0902d14d8adb97a18ba804ffecf6830"),
        Language.SWEDISH to pack("sv", "bf847077447cc7d798d7318799a25684435c7a0707db994639ba41ca7fc24258"),
        Language.NORWEGIAN to pack("nb", "4446279d718fe8984f1cf953534a79d133ee688138b636677553da45f3c9c6e4"),
        Language.DANISH to pack("da", "d2db11c4d5a505091585114bd871c2969bf81088d994d57ba08ff0374cee03a6"),
        Language.FINNISH to pack("fi", "192149e7cdd9e9ded793063be75065b377abf56180322af8ef6e9930177f6608"),
        Language.CZECH to pack("cs", "6619b589808e3b86f9c4b211448cbbf29c74e885b625dd782757d6d615f23af6"),
        Language.SLOVAK to pack("sk", "99e178da05596152178a2b95c006024909a8434089997cb1fee75a08f1b3f1c3"),
        Language.HUNGARIAN to pack("hu", "4ff638ef439e44436e1ce2efa2a8f3c4e57750b02a8fe002383c999ea0f6669b"),
        Language.ROMANIAN to pack("ro", "56aceeee824d23531d41af66041257da624fbf7caf6ebf90889486eed60170dd"),
        Language.CROATIAN to pack("hr", "3821145f10180ea3d7c553c4f975120ceda655abe482e1bd0092f57fbdb15085"),
        Language.BOSNIAN to pack("bs", "bf4f750c931833400e006336e414b7e2bd4ba84a8485ff2481170272216c45a8"),
        Language.ESTONIAN to pack("et", "c35dccc9a00f1ed700b0ad1e7b6d9e0e1b97e067c89406f0e4ff18fd9c86f703"),
        Language.LATVIAN to pack("lv", "bba028814a8222a6729ec98cb79f321d4324f9af4f449504a3e22dade71deb03"),
        Language.LITHUANIAN to pack("lt", "c65b61deabd30205222634a8e620de7d72a3cf9fd6345fe4527c2464d833afbb"),
        Language.MALAY to pack("ms", "3a152c8e973600a31c78bb4fc0df899c22c175e68351eea0b1d7949e472cee4b"),
        Language.INDONESIAN to pack("id", "3d46435806dcce1d9983fd65350b522e44a5335c948b838608dba40593594e63"),
        Language.SWAHILI to pack("sw", "e56e934a2efebf51759052d29f6035bdb28e6855a2cb608be6553f02fbf1a96b"),
        Language.TAGALOG to pack("tl", "dcec9f3e511bf0b47e99caecc81c6be67594719b1d655489ca444e2852d75400"),
        Language.SERBIAN to pack("sr", "c037ff8250df39d49763a507d376d3dee062d59e783845494b01670d402f8ece"),
        Language.RUSSIAN to pack("ru", "3fefe7e52aac65ad00827de09a0195903efd40f0638ea3768fb9de9d6616223c"),
        Language.UKRAINIAN to pack("uk", "822f4feff151d74a9bfb93984fdf070d4e823ad675ffa342e8ddc26d0fcb822b"),
        Language.AZERBAIJANI to pack("az", "b481c9776e739fb9986a4cb4577aa35823f5a684390b6b904a3c6009d25aa300"),
        Language.UZBEK to pack("uz", "1cc80dc94c0a48686497eb5bbff8b8591ae21951af5a1aee9b14ef7ab7b67a58"),
        Language.SLOVENIAN to pack("sl", "e4dade2d73c6d38cdd179bc5543f521d558caa5b8c7e0d5df5a3ef129d11d41f")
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
