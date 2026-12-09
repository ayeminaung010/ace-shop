package com.example.demo.service;

import java.io.IOException;
import java.util.Map;

import org.springframework.web.multipart.MultipartFile;

/** Stores uploaded images and returns the URL to show them with. */
public interface ImageStorage {
	Map<String, String> EXTENSIONS = Map.of("image/jpeg", "jpg", "image/png", "png", "image/webp", "webp", "image/gif", "gif");

	/** Returns the public URL, or null when no file was sent. */
	String store(MultipartFile file) throws IOException;

	void delete(String url);

	/** Only raster images: SVG/HTML uploads could run script on our origin. */
	static String extensionOf(MultipartFile file) {
		String ext = EXTENSIONS.get(file.getContentType());
		if (ext == null) {
			throw new IllegalArgumentException("Please upload a JPG, PNG, WebP or GIF image.");
		}
		return ext;
	}
}
