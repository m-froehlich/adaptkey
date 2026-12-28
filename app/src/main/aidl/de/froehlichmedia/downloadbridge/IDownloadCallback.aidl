// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.downloadbridge;

import android.app.PendingIntent;
import android.os.ParcelFileDescriptor;

/**
 * Receives the progress of one request. The client implements it.
 */
oneway interface IDownloadCallback
{
    /**
     * The user has to confirm the request. The client opens the confirmation from its visible activity.
     *
     * @param confirmation opens the confirmation of the bridge
     */
    void onConfirmationRequired( in PendingIntent confirmation ) = 0;
    
    /**
     * The server delivers the file.
     *
     * @param stream the read end of a pipe with the contents of the file
     * @param offset the position in the file at which the stream really begins: the requested offset or 0
     * @param totalSize the size of the whole file in bytes, or -1 if unknown
     */
    void onStarted( in ParcelFileDescriptor stream, long offset, long totalSize ) = 1;
    
    /**
     * The request has ended. This is always the last call, and there is exactly one.
     *
     * @param status one of the STATUS constants of IDownloadBridge
     * @param bytesSent the number of bytes written to the stream, 0 if there was none
     */
    void onFinished( int status, long bytesSent ) = 2;
}
