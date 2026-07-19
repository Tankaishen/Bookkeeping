package jwt

import (
	"testing"
	"time"

	"bookkeeping/config"
)

func testConfig() config.JWTConfig {
	return config.JWTConfig{
		Secret:        "test-secret-key",
		AccessExpiry:  2 * time.Hour,
		RefreshExpiry: 7 * 24 * time.Hour,
	}
}

func TestGenerateAndParseRoundtrip(t *testing.T) {
	cfg := testConfig()
	userID := uint(42)
	username := "alice"

	access, refresh, err := GenerateTokenPair(userID, username, cfg)
	if err != nil {
		t.Fatalf("GenerateTokenPair returned error: %v", err)
	}
	if access == "" || refresh == "" {
		t.Fatal("expected non-empty tokens")
	}

	// Parse access token
	claims, err := ParseToken(access, cfg.Secret)
	if err != nil {
		t.Fatalf("ParseToken(access) returned error: %v", err)
	}
	if claims.UserID != userID {
		t.Errorf("UserID = %d, want %d", claims.UserID, userID)
	}
	if claims.Username != username {
		t.Errorf("Username = %q, want %q", claims.Username, username)
	}
	if claims.TokenType != "access" {
		t.Errorf("TokenType = %q, want %q", claims.TokenType, "access")
	}

	// Parse refresh token
	rClaims, err := ParseToken(refresh, cfg.Secret)
	if err != nil {
		t.Fatalf("ParseToken(refresh) returned error: %v", err)
	}
	if rClaims.UserID != userID {
		t.Errorf("refresh UserID = %d, want %d", rClaims.UserID, userID)
	}
	if rClaims.Username != username {
		t.Errorf("refresh Username = %q, want %q", rClaims.Username, username)
	}
	if rClaims.TokenType != "refresh" {
		t.Errorf("refresh TokenType = %q, want %q", rClaims.TokenType, "refresh")
	}
}

func TestParseTokenExpired(t *testing.T) {
	cfg := config.JWTConfig{
		Secret:        "test-secret-key",
		AccessExpiry:  -1 * time.Hour, // already expired
		RefreshExpiry: 7 * 24 * time.Hour,
	}

	access, _, err := GenerateTokenPair(1, "bob", cfg)
	if err != nil {
		t.Fatalf("GenerateTokenPair returned error: %v", err)
	}

	_, err = ParseToken(access, cfg.Secret)
	if err == nil {
		t.Fatal("expected error for expired token, got nil")
	}
}

func TestParseTokenWrongSecret(t *testing.T) {
	cfg := testConfig()

	access, _, err := GenerateTokenPair(1, "charlie", cfg)
	if err != nil {
		t.Fatalf("GenerateTokenPair returned error: %v", err)
	}

	_, err = ParseToken(access, "wrong-secret")
	if err == nil {
		t.Fatal("expected error for wrong secret, got nil")
	}
}

func TestAccessTokenExpiryDuration(t *testing.T) {
	cfg := testConfig()

	access, _, err := GenerateTokenPair(1, "dave", cfg)
	if err != nil {
		t.Fatalf("GenerateTokenPair returned error: %v", err)
	}

	claims, err := ParseToken(access, cfg.Secret)
	if err != nil {
		t.Fatalf("ParseToken returned error: %v", err)
	}

	expiresAt := claims.ExpiresAt.Time
	expected := time.Now().Add(cfg.AccessExpiry)
	diff := expiresAt.Sub(expected)
	if diff < -5*time.Second || diff > 5*time.Second {
		t.Errorf("access token expiry = %v, want ~%v (diff %v)", expiresAt, expected, diff)
	}
}

func TestRefreshTokenExpiryDuration(t *testing.T) {
	cfg := testConfig()

	_, refresh, err := GenerateTokenPair(1, "eve", cfg)
	if err != nil {
		t.Fatalf("GenerateTokenPair returned error: %v", err)
	}

	claims, err := ParseToken(refresh, cfg.Secret)
	if err != nil {
		t.Fatalf("ParseToken returned error: %v", err)
	}

	expiresAt := claims.ExpiresAt.Time
	expected := time.Now().Add(cfg.RefreshExpiry)
	diff := expiresAt.Sub(expected)
	if diff < -5*time.Second || diff > 5*time.Second {
		t.Errorf("refresh token expiry = %v, want ~%v (diff %v)", expiresAt, expected, diff)
	}
}
