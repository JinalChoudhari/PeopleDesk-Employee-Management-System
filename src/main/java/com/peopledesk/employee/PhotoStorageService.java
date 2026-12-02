package com.peopledesk.employee;

import com.peopledesk.common.BusinessException;
import com.peopledesk.config.AppProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.PathResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

/** Profile photos are stored on disk (JPG or PNG, max 2 MB); only the file name is saved in the database. */
@Service
@RequiredArgsConstructor
public class PhotoStorageService {

    private static final long MAX_BYTES = 2L * 1024 * 1024;

    private final AppProperties props;

    private Path dir() {
        return Paths.get(props.getUploadDir(), "photos").toAbsolutePath().normalize();
    }

    /** Validates and stores the file; returns the stored file name. */
    public String save(MultipartFile file) {
        if (file.getSize() > MAX_BYTES) throw new BusinessException("The photo is too large. The maximum size is 2 MB.");
        byte[] header = new byte[4];
        int read;
        try (InputStream in = file.getInputStream()) {
            read = in.read(header);
        } catch (IOException e) {
            throw new BusinessException("The photo could not be read. Please try again.");
        }
        String ext;
        if (read >= 3 && (header[0] & 0xFF) == 0xFF && (header[1] & 0xFF) == 0xD8 && (header[2] & 0xFF) == 0xFF) {
            ext = ".jpg";
        } else if (read == 4 && (header[0] & 0xFF) == 0x89 && header[1] == 'P' && header[2] == 'N' && header[3] == 'G') {
            ext = ".png";
        } else {
            throw new BusinessException("Only JPG or PNG photos are allowed.");
        }
        try {
            Files.createDirectories(dir());
            String name = UUID.randomUUID() + ext;
            try (InputStream in = file.getInputStream()) {
                Files.copy(in, dir().resolve(name), StandardCopyOption.REPLACE_EXISTING);
            }
            return name;
        } catch (IOException e) {
            throw new BusinessException("The photo could not be saved. Please try again.");
        }
    }

    public void delete(String name) {
        if (name == null || name.isBlank()) return;
        try {
            Files.deleteIfExists(dir().resolve(Paths.get(name).getFileName()));
        } catch (IOException ignored) {
            // an orphaned file is harmless
        }
    }

    public Resource load(String name) {
        Path file = dir().resolve(Paths.get(name).getFileName()).normalize();
        if (!file.startsWith(dir()) || !Files.exists(file)) throw new BusinessException("Photo not found.");
        return new PathResource(file);
    }

    public static boolean isPng(String name) {
        return name != null && name.toLowerCase().endsWith(".png");
    }
}
