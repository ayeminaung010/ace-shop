package com.example.demo.service;

import java.io.IOException;
import java.util.Map;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.cloudinary.Cloudinary;

/** Used instead of local storage when CLOUDINARY_URL is set (e.g. on hosts with ephemeral disks). */
@Service
@ConditionalOnExpression("!'${cloudinary.url:}'.isEmpty()")
public class CloudinaryImageStorage implements ImageStorage {
	private static final String FOLDER = "ace-shop/";
	private final Cloudinary cloudinary;

	public CloudinaryImageStorage(@Value("${cloudinary.url}") String url) {
		this.cloudinary = new Cloudinary(url);
	}

	@Override
	public String store(MultipartFile file) throws IOException {
		if (file == null || file.isEmpty()) {
			return null;
		}
		ImageStorage.extensionOf(file);
		return cloudinary.uploader()
				.upload(file.getBytes(), Map.of("public_id", FOLDER + UUID.randomUUID(), "secure", true))
				.get("secure_url").toString();
	}

	@Override
	public void delete(String url) {
		if (url == null || !url.contains("/" + FOLDER)) {
			return;
		}
		String publicId = url.substring(url.indexOf(FOLDER), url.lastIndexOf('.'));
		try {
			cloudinary.uploader().destroy(publicId, Map.of());
		} catch (Exception ignored) {
			// an orphaned remote image is harmless
		}
	}
}
