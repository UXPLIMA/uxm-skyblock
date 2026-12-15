package com.uxplima.uxmskyblock.persistence.storage.s3;

import java.io.IOException;

public interface S3HttpTransport {

    S3HttpResponse send(S3HttpRequest request) throws IOException, InterruptedException;
}
