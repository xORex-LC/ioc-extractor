package com.iocextractor.adapter.out.source;

import org.apache.tika.extractor.EmbeddedDocumentExtractor;
import org.apache.tika.metadata.Metadata;
import org.xml.sax.ContentHandler;

import java.io.InputStream;

/** Keeps attached resources outside the ordinary document text contract. */
enum SkipDocumentAttachments implements EmbeddedDocumentExtractor {
    INSTANCE;

    @Override
    public boolean shouldParseEmbedded(Metadata metadata) { return false; }

    @Override
    public void parseEmbedded(InputStream input, ContentHandler output, Metadata metadata, boolean outputHtml) {
        // The owning parser still owns the attachment stream.
    }
}
