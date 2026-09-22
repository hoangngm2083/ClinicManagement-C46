package com.clinic.c46.platform.file.domain.service;

/** Where uploaded files end up; the aggregate only needs to know the resulting URL. */
public interface ObjectStorage {

    String uploadBytes(byte[] content, String fileName, String contentType);
}
