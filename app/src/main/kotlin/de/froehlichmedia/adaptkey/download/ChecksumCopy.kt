// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.download

import java.io.InputStream
import java.io.OutputStream
import java.security.DigestInputStream
import java.security.MessageDigest

/**
 * D-680: copies this stream to its end and calculates the checksum on the way, so that large files are read only once.
 *
 * @param output receives the contents
 * @return the SHA-256 in lower-case hexadecimal digits
 */
fun InputStream.copyWithSha256(output: OutputStream): String {
    val digest = MessageDigest.getInstance("SHA-256")
    DigestInputStream(this, digest).copyTo(output, 64 * 1024)
    return digest.digest().joinToString("") { "%02x".format(it) }
}
