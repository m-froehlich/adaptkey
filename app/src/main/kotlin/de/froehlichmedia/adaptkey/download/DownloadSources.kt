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
    private const val PACK_COMMIT = "6d152da8a21da06c040fe08a2cbf2dae7f048d15"
    
    private fun pack(code: String, sha256: String) = Download(
        "https://raw.githubusercontent.com/m-froehlich/adaptkey/$PACK_COMMIT/language-packs/adaptkey-lang-$code.zip", sha256
    )
    
    /** The language packs. The checksums are written by `dictionaries/pack_checksum.py`. */
    val PACKS: Map<Language, Download> = mapOf(
        Language.GERMAN to pack("de", "d8ce74cb8541b17d603098e079b0676cfd5d84db4bf822729ddc61d6a70e5d5e"),
        Language.GREEK to pack("el", "a3b14c22c47335161816d547fc4b1d3e2e31776adc61bae09bc570b4bc972160"),
        Language.FRENCH to pack("fr", "a322d717d60866e09c939b81193f9f6ff89a4150756c59493643238f16448b47"),
        Language.SPANISH to pack("es", "17f4797195163456857e07d616646aeab8bb198aaae3c168e7405af4b68b8050"),
        Language.PORTUGUESE to pack("pt", "0d92ec74474e81682044efe5db56d66a5ea41f450c5ba02d2a3349192d6ecbab"),
        Language.ITALIAN to pack("it", "a3af8959d35619b09dbdd3b96ba20fe8410621ccf93e36d63acc7a644c4e8312"),
        Language.DUTCH to pack("nl", "668834fe9d548ea9c4da07ad0ced9ecc8115e7794ad5af88c674801ffe2d4c6d"),
        Language.POLISH to pack("pl", "6ea008968aa158bcc0546745302fe7ea8b9789ebbaf63ed51e78b40e7a17f9cc"),
        Language.TURKISH to pack("tr", "fdec661c30002e3aa37b3220d6758b58bc4ae78fd952a519fde019027e1ce2aa"),
        Language.SWEDISH to pack("sv", "93c70aeb9a25286a85df003710eb78ae6d22d5c7a837f946f2819b767f49de29"),
        Language.NORWEGIAN to pack("nb", "17f5a05fbe48b8f59994ca3f07e9ae30a71048b38577b01d0873de6f0889c637"),
        Language.DANISH to pack("da", "6a018d7179288da43ddc08e301d3a8d40d3f46161ff005f7a27d904ca301142e"),
        Language.FINNISH to pack("fi", "192ed486c3b2dcab09ba7879b611116133826d0d274a8b7ceccb4b1b45e20a02"),
        Language.CZECH to pack("cs", "0942e3636974a6d0f65928c4095b5a49495a1a6f9692cc37b2737923d5c69f92"),
        Language.SLOVAK to pack("sk", "8ebf873f9d4bce4e66a37d46aa7537ace4b11d9dbeb245a4063adb9359b89104"),
        Language.HUNGARIAN to pack("hu", "f090ec23e4e06133bac2c1b766abe1982a1d569133a6e0de48058705578f8058"),
        Language.ROMANIAN to pack("ro", "fd9ed610ac8a1e5fef12c718c54c2a4020be0147ee5e93e1352d7cc3aaa0f364"),
        Language.CROATIAN to pack("hr", "31a9b6625ea52b4f6c05af8531198d74fd87add79334f255c6129b4db2a2e39f"),
        Language.BOSNIAN to pack("bs", "29a3c2178216f72a195f09f713d03fcb812cdbc5546c1ed7bed95a0cc206512c"),
        Language.ESTONIAN to pack("et", "191a6f0018aa91398b3005c04d1df813db8fc1b8c799b5490bce14b56d1132a7"),
        Language.LATVIAN to pack("lv", "f73f13bd316f5a02d05842bed311ed71c0aef7e161189de1b3bea6887e771f29"),
        Language.LITHUANIAN to pack("lt", "32d11431b12ce7a9c30cbdb6f29514cf31b3dbf0655a726af930f647f45827fb"),
        Language.MALAY to pack("ms", "40c9ead85e0eb4f2303e28a76432f02c66099526bf4db3a97dfb4d46b6e90919"),
        Language.INDONESIAN to pack("id", "d0e690fc0d023bedbc51fc17b7047a66da202014f605476744819e854e5817f8"),
        Language.SWAHILI to pack("sw", "2923882774a25b839e097c2381fb5b4d79f378a352e940f2fd64415809b409a8"),
        Language.TAGALOG to pack("tl", "ff5dfeadaf21abc2a93ceb47c7b630d280c10352908cb2d98342d5c55bbb8f77"),
        Language.SERBIAN to pack("sr", "6e60aff6b50111ab5b1e9c6fc1869185c76c61822b4a4eb95ee2c82fb3da6bd6"),
        Language.RUSSIAN to pack("ru", "30b0be741b9366a02e73fad0669c39f87e561d81c1fe2727ca9e23fd0163fec1"),
        Language.UKRAINIAN to pack("uk", "ec61ee91815b7736287bc90d612ed14f2aea05bb4509241a3d9707de6cb8017c"),
        Language.AZERBAIJANI to pack("az", "555fd492dda8b8225ac5d90b27f092b2c9e43712b9cc3b1541ee2911fd5adbbc"),
        Language.UZBEK to pack("uz", "ffbcc206cba0236b2b0e2648fef9c1a77ad37eace757378d2063f3a893cd2b1e"),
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
