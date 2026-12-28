// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.downloadbridge;

import de.froehlichmedia.downloadbridge.IDownload;
import de.froehlichmedia.downloadbridge.IDownloadCallback;

/**
 * Entry point of a download bridge, returned when a client binds to its service. See SPEC.md for the binding rules.
 */
interface IDownloadBridge
{
    /** The version of the contract that this file describes. */
    const int VERSION = 1;
    
    /** The file was handed over completely. */
    const int STATUS_OK = 0;
    
    /** The user declined the request. */
    const int STATUS_DECLINED = 1;
    
    /** The client or the user cancelled the request or the download. */
    const int STATUS_CANCELLED = 2;
    
    /** The address or the offset breaks the rules of the contract. */
    const int STATUS_INVALID_REQUEST = 3;
    
    /** The bridge refuses the address, such as one in a private network. */
    const int STATUS_BLOCKED = 4;
    
    /** There is no connection, or it was lost. Trying again later may help. */
    const int STATUS_NETWORK_ERROR = 5;
    
    /** The server did not deliver the file. */
    const int STATUS_SERVER_ERROR = 6;
    
    /** The server has no data at the requested offset. The client discards its partial file. */
    const int STATUS_INVALID_OFFSET = 7;
    
    /** The bridge accepts no further request at the moment. */
    const int STATUS_BUSY = 8;
    
    /** Any other failure inside the bridge. */
    const int STATUS_INTERNAL_ERROR = 9;
    
    /**
     * @return the version of the contract that the bridge implements
     */
    int getVersion() = 0;
    
    /**
     * Requests one file. Returns at once; everything else is reported to the callback.
     *
     * @param url the https address of the file
     * @param offset the number of bytes the client already has, 0 for the whole file
     * @param callback receives the result
     *
     * @return the handle for cancelling the request
     */
    IDownload fetch( String url, long offset, IDownloadCallback callback ) = 1;
}
