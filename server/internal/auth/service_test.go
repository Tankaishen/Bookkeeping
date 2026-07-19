package auth

import (
	"testing"
)

func TestHashPassword(t *testing.T) {
	password := "securePass123"
	hash, err := hashPassword(password)
	if err != nil {
		t.Fatalf("hashPassword returned error: %v", err)
	}
	if hash == "" {
		t.Fatal("hashPassword returned empty hash")
	}
	if hash == password {
		t.Fatal("hash should not equal plaintext password")
	}
}

func TestVerifyPassword(t *testing.T) {
	password := "securePass123"
	hash, err := hashPassword(password)
	if err != nil {
		t.Fatalf("hashPassword returned error: %v", err)
	}

	// Correct password should verify
	if !verifyPassword(hash, password) {
		t.Fatal("verifyPassword should return true for correct password")
	}

	// Wrong password should not verify
	if verifyPassword(hash, "wrongPassword") {
		t.Fatal("verifyPassword should return false for wrong password")
	}
}

func TestVerifyPasswordEmptyHash(t *testing.T) {
	if verifyPassword("", "password") {
		t.Fatal("verifyPassword should return false for empty hash")
	}
}

func TestValidateRegisterInput_Valid(t *testing.T) {
	err := validateRegisterInput("testuser", "password123", "test@example.com")
	if err != nil {
		t.Fatalf("expected no error for valid input, got: %v", err)
	}
}

func TestValidateRegisterInput_EmptyUsername(t *testing.T) {
	err := validateRegisterInput("", "password123", "test@example.com")
	if err == nil {
		t.Fatal("expected error for empty username")
	}
}

func TestValidateRegisterInput_ShortUsername(t *testing.T) {
	err := validateRegisterInput("ab", "password123", "test@example.com")
	if err == nil {
		t.Fatal("expected error for username shorter than 3 characters")
	}
}

func TestValidateRegisterInput_ShortPassword(t *testing.T) {
	err := validateRegisterInput("testuser", "12345", "test@example.com")
	if err == nil {
		t.Fatal("expected error for password shorter than 6 characters")
	}
}

func TestValidateRegisterInput_InvalidEmail(t *testing.T) {
	err := validateRegisterInput("testuser", "password123", "invalid-email")
	if err == nil {
		t.Fatal("expected error for invalid email")
	}
}

func TestValidateRegisterInput_EmptyEmail(t *testing.T) {
	err := validateRegisterInput("testuser", "password123", "")
	if err == nil {
		t.Fatal("expected error for empty email")
	}
}
