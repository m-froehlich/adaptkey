// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.downloadbridge;

/**
 * Handle of one request.
 */
oneway interface IDownload
{
    /**
     * Cancels the request or the running download. Has no effect once it has ended.
     */
    void cancel() = 0;
}
