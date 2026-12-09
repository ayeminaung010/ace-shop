package com.example.demo.service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/** Default storage: files under app.upload-dir, served at /uploads/** (see WebConfig). */
@Service
@ConditionalOnExpression("'${cloudinary.url:}'.isEmpty()")
public class LocalImageStorage implements ImageStorage {
	private final Path dir;

	public LocalImageStorage(@Value("${app.upload-dir}") String dir) throws IOException {
		this.dir = Files.createDirectories(Path.of(dir).toAbsolutePath());
	}

	@Override
	public String store(MultipartFile file) throws IOException {
		if (file == null || file.isEmpty()) {
			return null;
		}
		String name = UUID.randomUUID() + "." + ImageStorage.extensionOf(file);
		try (InputStream in = file.getInputStream()) {
			Files.copy(in, dir.resolve(name), StandardCopyOption.REPLACE_EXISTING);
		}
		return "/uploads/" + name;
	}

	@Override
	public void delete(String url) {
		if (url == null || !url.startsWith("/uploads/")) {
			return; // seed images and external URLs aren't ours to delete
		}
		Path file = dir.resolve(url.substring("/uploads/".length())).normalize();
		if (file.startsWith(dir)) {
			try {
				Files.deleteIfExists(file);
			} catch (IOException ignored) {
				// an orphaned file is harmless
			}
		}
	}
}
