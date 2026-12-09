package com.portfolio.ecommerce.catalog.storage;

import com.portfolio.ecommerce.common.exception.BadRequestException;
import com.portfolio.ecommerce.config.StorageProperties;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Iterator;
import java.util.Locale;
import java.util.UUID;

/**
 * Armazenamento local em disco. O tipo real do arquivo é detectado pelos bytes (ImageIO),
 * não pelo Content-Type declarado pelo cliente. Apenas JPEG, PNG e GIF são aceitos.
 */
@Component
public class LocalImageStorage implements ImageStorage {

    private static final long MAX_BYTES = 5L * 1024 * 1024;

    private final Path directory;
    private final String publicPath;

    public LocalImageStorage(StorageProperties properties) {
        this.directory = Path.of(properties.localDir()).toAbsolutePath().normalize();
        this.publicPath = properties.publicPath();
    }

    @Override
    public StoredImage store(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Envie um arquivo de imagem");
        }
        if (file.getSize() > MAX_BYTES) {
            throw new BadRequestException("A imagem deve ter no máximo 5 MB");
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException ex) {
            throw new IllegalStateException("Não foi possível ler o arquivo enviado", ex);
        }

        String extension = detectExtension(bytes);
        String storageKey = UUID.randomUUID() + "." + extension;

        try {
            Files.createDirectories(directory);
            Files.write(directory.resolve(storageKey), bytes);
        } catch (IOException ex) {
            throw new IllegalStateException("Não foi possível salvar a imagem", ex);
        }

        return new StoredImage(storageKey, publicPath + "/" + storageKey);
    }

    @Override
    public void delete(String storageKey) {
        if (storageKey == null || storageKey.isBlank()) {
            return;
        }
        Path target = directory.resolve(storageKey).normalize();
        if (!target.startsWith(directory)) {
            return; // impede path traversal
        }
        try {
            Files.deleteIfExists(target);
        } catch (IOException ex) {
            throw new IllegalStateException("Não foi possível remover a imagem", ex);
        }
    }

    /** Detecta o formato real pelos bytes e devolve a extensão correspondente. */
    private static String detectExtension(byte[] bytes) {
        try (InputStream input = new ByteArrayInputStream(bytes);
             ImageInputStream imageInput = ImageIO.createImageInputStream(input)) {
            if (imageInput == null) {
                throw invalidImage();
            }
            Iterator<ImageReader> readers = ImageIO.getImageReaders(imageInput);
            if (!readers.hasNext()) {
                throw invalidImage();
            }
            ImageReader reader = readers.next();
            try {
                String format = reader.getFormatName().toLowerCase(Locale.ROOT);
                return switch (format) {
                    case "jpeg", "jpg" -> "jpg";
                    case "png" -> "png";
                    case "gif" -> "gif";
                    default -> throw invalidImage();
                };
            } finally {
                reader.dispose();
            }
        } catch (IOException ex) {
            throw invalidImage();
        }
    }

    private static BadRequestException invalidImage() {
        return new BadRequestException("Arquivo de imagem inválido. Envie JPEG, PNG ou GIF.");
    }
}
