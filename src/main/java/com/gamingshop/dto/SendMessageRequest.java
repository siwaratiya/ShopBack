package com.gamingshop.dto;

import lombok.Data;

@Data
public class SendMessageRequest {
	private String sessionId;
	private String imageUrl;
	private String message;
	private String senderType; // CLIENT or ADMIN
	private String senderName;
}
