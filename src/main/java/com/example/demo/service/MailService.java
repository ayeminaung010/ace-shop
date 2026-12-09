package com.example.demo.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

import com.example.demo.model.Order;

import jakarta.mail.internet.MimeMessage;

@Service
public class MailService {
	private static final Logger log = LoggerFactory.getLogger(MailService.class);

	private final JavaMailSender mailSender;
	private final TemplateEngine templateEngine;
	private final String from;

	public MailService(JavaMailSender mailSender, TemplateEngine templateEngine, @Value("${app.mail.from}") String from) {
		this.mailSender = mailSender;
		this.templateEngine = templateEngine;
		this.from = from;
	}

	public void sendOrderMail(String to, String subject, String template, Order order) {
		Context context = new Context();
		context.setVariable("order", order);
		context.setVariable("orderNumber", order.getOrderNumber());
		context.setVariable("transactionId", order.getPayment().getTransactionId());
		context.setVariable("totalPrice", order.getTotalPrice());
		send(to, subject, template, context);
	}

	/** Best effort: a mail outage must never fail an order or a password reset request. */
	public void send(String to, String subject, String template, Context context) {
		try {
			MimeMessage message = mailSender.createMimeMessage();
			MimeMessageHelper helper = new MimeMessageHelper(message, "UTF-8");
			helper.setFrom(from);
			helper.setTo(to);
			helper.setSubject(subject);
			helper.setText(templateEngine.process(template, context), true);
			mailSender.send(message);
		} catch (Exception e) {
			log.warn("Could not send '{}' mail to {}: {}", subject, to, e.getMessage());
		}
	}
}
