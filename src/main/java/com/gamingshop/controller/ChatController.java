package com.gamingshop.controller;

import com.gamingshop.dto.*;
import com.gamingshop.service.ChatService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import java.io.IOException;
import java.nio.file.*;
import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/api/chat")
@RequiredArgsConstructor
public class ChatController {
	@Value("${app.upload.chat-dir:uploads/chat}")
	private String chatUploadDir;

	private static final Set<String> ALLOWED_EXT = Set.of("jpg", "jpeg", "png", "gif", "webp");


	private final ChatService chatService;

	// ---- PUBLIC (CLIENT) ----

	@PostMapping("/session")
	public ResponseEntity<ApiResponse<ChatSessionDTO>> createSession(@RequestBody CreateSessionRequest request) {
		return ResponseEntity.ok(ApiResponse.success("Session created", chatService.createSession(request)));
	}
	@PostMapping("/upload")
	public ResponseEntity<ApiResponse<Map<String, String>>> uploadImage(@RequestParam("file") MultipartFile file)
			throws IOException {
		String type = file.getContentType();
		String original = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
		String ext = original.contains(".")
				? original.substring(original.lastIndexOf('.') + 1).toLowerCase() : "";

		if (file.isEmpty() || type == null || !type.startsWith("image/") || !ALLOWED_EXT.contains(ext)) {
			return ResponseEntity.badRequest().body(ApiResponse.error("Image invalide (jpg, png, gif, webp)"));
		}
		if (file.getSize() > 5 * 1024 * 1024) {
			return ResponseEntity.badRequest().body(ApiResponse.error("Image trop lourde (max 5 Mo)"));
		}

		Path dir = Paths.get(chatUploadDir).toAbsolutePath();
		Files.createDirectories(dir);
		String filename = UUID.randomUUID() + "." + ext;   // on ignore le nom d'origine (sécurité)
		Files.copy(file.getInputStream(), dir.resolve(filename));

		String url = ServletUriComponentsBuilder.fromCurrentContextPath()
				.path("/uploads/chat/").path(filename).toUriString();
		return ResponseEntity.ok(ApiResponse.success(Map.of("imageUrl", url)));
	}
	@PostMapping("/message")
	public ResponseEntity<ApiResponse<ChatSessionDTO>> sendMessage(@RequestBody SendMessageRequest request) {
		return ResponseEntity.ok(ApiResponse.success(chatService.sendMessage(request)));
	}

	@DeleteMapping("/message/{id}")
	public ResponseEntity<ApiResponse<ChatSessionDTO>> deleteOwnMessage(@PathVariable String id,
																		@RequestParam String sessionId) {
		return ResponseEntity.ok(ApiResponse.success("Message supprimé", chatService.deleteClientMessage(id, sessionId)));
	}

	@GetMapping("/session/{id}/messages")
	public ResponseEntity<ApiResponse<ChatSessionDTO>> getSession(@PathVariable String id) {
		return ResponseEntity.ok(ApiResponse.success(chatService.getSessionById(id)));
	}

	@GetMapping("/sessions/by-phone")
	public ResponseEntity<ApiResponse<List<ChatSessionDTO>>> getSessionsByPhone(@RequestParam String clientPhone) {
		return ResponseEntity.ok(ApiResponse.success(chatService.getSessionsByPhone(clientPhone)));
	}

	@GetMapping("/my-sessions")
	public ResponseEntity<ApiResponse<List<ChatSessionDTO>>> getMySessions(Authentication authentication) {
		String username = authentication.getName();
		return ResponseEntity.ok(ApiResponse.success(chatService.getMySessionsByUsername(username)));
	}

	// ---- ADMIN ONLY ----

	@GetMapping("/admin/sessions")
	@PreAuthorize("hasRole('ADMIN')")
	public ResponseEntity<ApiResponse<List<ChatSessionDTO>>> getAllSessions() {
		return ResponseEntity.ok(ApiResponse.success(chatService.getAllSessions()));
	}

	@GetMapping("/admin/unread-count")
	@PreAuthorize("hasRole('ADMIN')")
	public ResponseEntity<ApiResponse<Map<String, Long>>> getUnreadCount() {
		return ResponseEntity.ok(ApiResponse.success(Map.of("count", chatService.getUnreadCount())));
	}

	@PostMapping("/admin/session/{id}/read")
	@PreAuthorize("hasRole('ADMIN')")
	public ResponseEntity<ApiResponse<Void>> markAsRead(@PathVariable String id) {
		chatService.markSessionAsRead(id);
		return ResponseEntity.ok(ApiResponse.success("Marked as read", null));
	}

	@DeleteMapping("/admin/session/{id}")
	@PreAuthorize("hasRole('ADMIN')")
	public ResponseEntity<ApiResponse<Void>> closeAndDeleteSession(@PathVariable String id) {
		chatService.closeAndDeleteSession(id);
		return ResponseEntity.ok(ApiResponse.success("Session supprimée", null));
	}

	@PutMapping("/admin/message/{id}")
	@PreAuthorize("hasRole('ADMIN')")
	public ResponseEntity<ApiResponse<ChatSessionDTO>> editMessage(@PathVariable String id,
																   @RequestBody Map<String, String> body) {
		String newText = body.get("message");
		if (newText == null || newText.isBlank()) {
			return ResponseEntity.badRequest().body(ApiResponse.error("Le message ne peut pas être vide"));
		}
		return ResponseEntity.ok(ApiResponse.success("Message modifié", chatService.editMessage(id, newText)));
	}

	@DeleteMapping("/admin/message/{id}")
	@PreAuthorize("hasRole('ADMIN')")
	public ResponseEntity<ApiResponse<ChatSessionDTO>> deleteMessage(@PathVariable String id) {
		return ResponseEntity.ok(ApiResponse.success("Message supprimé", chatService.deleteMessage(id)));
	}
}