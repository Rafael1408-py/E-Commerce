package com.portfolio.ecommerce.catalog.storage;

import org.springframework.web.multipart.MultipartFile;

/** Porta de armazenamento de imagens (implementações local e, futuramente, S3). */
public interface ImageStorage {

    StoredImage store(MultipartFile file);

    void delete(String storageKey);

    record StoredImage(String storageKey, String url) {
    }
}
