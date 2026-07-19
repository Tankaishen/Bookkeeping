package ledger

import (
	"strings"
	"testing"
)

func TestValidateLedgerName(t *testing.T) {
	tests := []struct {
		name    string
		input   string
		wantErr bool
	}{
		{"valid name", "My Ledger", false},
		{"valid single char", "A", false},
		{"valid max length", strings.Repeat("a", 100), false},
		{"empty name", "", true},
		{"whitespace only", "   ", true},
		{"too long", strings.Repeat("a", 101), true},
	}

	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			err := validateLedgerName(tt.input)
			if (err != nil) != tt.wantErr {
				t.Errorf("validateLedgerName(%q) error = %v, wantErr %v", tt.input, err, tt.wantErr)
			}
		})
	}
}
