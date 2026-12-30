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
    private const val PACK_COMMIT = "48d97e3eb31892160ce938328eb63964db1e8209"
    
    private fun pack(code: String, sha256: String) = Download(
        "https://raw.githubusercontent.com/m-froehlich/adaptkey/$PACK_COMMIT/language-packs/adaptkey-lang-$code.zip", sha256
    )
    
    /** The language packs. The checksums are written by `dictionaries/pack_checksum.py`. */
    val PACKS: Map<Language, Download> = mapOf(
        Language.GERMAN to pack("de", "4513427c8062344f8568477c52524a0c0bacaa43dd619a009be2e896b4235664"),
        Language.GREEK to pack("el", "a3b14c22c47335161816d547fc4b1d3e2e31776adc61bae09bc570b4bc972160"),
        Language.FRENCH to pack("fr", "3e5bb70adfade0baf3c5b0a5da4ebdd851f37bce511bce5f1323a312bcdfd1e7"),
        Language.SPANISH to pack("es", "a59b2c373bd248999fbe12de398645d35809f7d03936b670abd5e284434cc52e"),
        Language.PORTUGUESE to pack("pt", "7811d3d55cca7ae718d7701a5efe8ac441d4efa60dc52cd278f703cecd20205d"),
        Language.ITALIAN to pack("it", "4a1741386cba1088f2cd08b291c96a76037943d8b34c65d9c42b6181db34f524"),
        Language.DUTCH to pack("nl", "fce0568f672ec97ab7a17e24f545acedff68117fcfeb4646b46bf9bfda5ae5f7"),
        Language.POLISH to pack("pl", "bd454fb50b7c7fda51f99b56255001e43c083ad944cd61ecc79ba905e91cfe4d"),
        Language.TURKISH to pack("tr", "3ed7a4e81e71626ddb350965f26644277f7c185c0ad4a3ecb24b50814318cae2"),
        Language.SWEDISH to pack("sv", "5253559365d3de8897a65a7741b0481a3da1f86bc3c19211bd0979e1441336e6"),
        Language.NORWEGIAN to pack("nb", "f418760b3775e0fdfff2d998fd1439c1806e31fa61542e48b3c86ed9ab197466"),
        Language.DANISH to pack("da", "970725e22af9bd7ef43cd9d86cf97693c2f664aa63fecf7879fb125f5a72cf39"),
        Language.FINNISH to pack("fi", "69457b9daa13af0563e703df366b5091943dbeed34c1bfe5632db67b459feac4"),
        Language.CZECH to pack("cs", "b84e2b6c6f0399927ed30514e990cb48e9808a28072fae40ce67d39130d4aa69"),
        Language.SLOVAK to pack("sk", "8349f2b5bf06d063257b55eda7119cd26b8dbad2ee9e9608fbae8acf2c694289"),
        Language.HUNGARIAN to pack("hu", "cb3d38fa6c28e35cf9bdeecc37cc66f9a04727fb78c948b94f8625934ef75494"),
        Language.ROMANIAN to pack("ro", "b901efadbbe0405fc60098b25fcd2c7f5fbe499575e590eaa7931934cf760b5b"),
        Language.CROATIAN to pack("hr", "41e136fd1c6d637d53b4e82ab693cb72d2597b05474c01e6b3eadfb87483d56c"),
        Language.BOSNIAN to pack("bs", "3af1d23a125a7955f733bf1810bd806c5cef9f92a061eea17f613f252e958a38"),
        Language.ESTONIAN to pack("et", "ed433812becf5d1d728a23a829828e374d1410e8beae35392aef5079c1052da6"),
        Language.LATVIAN to pack("lv", "7bbe3edd7e5a046bb1074869568e10fef2d4056d356d75a071f0f8e539a34e96"),
        Language.LITHUANIAN to pack("lt", "731348a82a72361aab1206b8766663c116719bc1fa3c6baf9184837f8b1afcd0"),
        Language.MALAY to pack("ms", "eeac873256c6861a584957a33a1115f241ce9415afb4e5c6e2ef38875012e05c"),
        Language.INDONESIAN to pack("id", "a46821ce6f3343b74b302363bb1f388b8e46f6cd507fcda99e73d22b42c37c4e"),
        Language.SWAHILI to pack("sw", "a768d1428027fef4629a8f57cb9505f62f7e3bc8e060780a951f2281750ea28c"),
        Language.TAGALOG to pack("tl", "39245e3f6a8ecd28a6def0effcd08277b3d30868bc3860ffcc687e8ecb2496f8"),
        Language.SERBIAN to pack("sr", "6e60aff6b50111ab5b1e9c6fc1869185c76c61822b4a4eb95ee2c82fb3da6bd6"),
        Language.RUSSIAN to pack("ru", "7554dcb7cff7eed77971ee831c3378d5752797e38f4e966f50b913a901f41d3a"),
        Language.UKRAINIAN to pack("uk", "ec61ee91815b7736287bc90d612ed14f2aea05bb4509241a3d9707de6cb8017c"),
        Language.AZERBAIJANI to pack("az", "f76868caa42e1dcf4ec0474de3798da739d852dbbc9365f61a5fed69f3731e62"),
        Language.UZBEK to pack("uz", "ac5bf9ec55b38fbfc515144d6ca4cb65eb075d6bc4dde8264077099ed83f3e6a"),
        Language.SLOVENIAN to pack("sl", "cceef81cf92be7708867e38f5cb7fe064a00f32ae269314650dd4a5814778486")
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
