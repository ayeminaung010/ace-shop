package com.example.demo.security;

import org.springframework.data.mapping.PropertyReferenceException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;

import jakarta.persistence.EntityNotFoundException;

/** Bad ids and bad sort/filter params are "not found", not server errors. */
@ControllerAdvice
public class ErrorAdvice {
	@ExceptionHandler({ EntityNotFoundException.class, PropertyReferenceException.class,
			org.springframework.orm.jpa.JpaObjectRetrievalFailureException.class })
	@ResponseStatus(HttpStatus.NOT_FOUND)
	String notFound() {
		return "error/404";
	}
}
