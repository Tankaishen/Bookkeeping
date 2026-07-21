package bill

import (
	"testing"
)

func TestValidateBillType(t *testing.T) {
	tests := []struct {
		name    string
		billType string
		wantErr bool
	}{
		{"income ok", "income", false},
		{"expense ok", "expense", false},
		{"transfer ok", "transfer", false},
		{"invalid type error", "refund", true},
		{"empty type error", "", true},
	}

	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			err := validateBillType(tt.billType)
			if tt.wantErr && err == nil {
				t.Errorf("expected error for type %q, got nil", tt.billType)
			}
			if !tt.wantErr && err != nil {
				t.Errorf("expected no error for type %q, got %v", tt.billType, err)
			}
		})
	}
}

func TestValidateAmount(t *testing.T) {
	tests := []struct {
		name    string
		amount  float64
		wantErr bool
	}{
		{"positive ok", 100.50, false},
		{"small positive ok", 0.01, false},
		{"zero error", 0, true},
		{"negative error", -10, true},
		{"too large error", 1000000000000, true},
	}

	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			err := validateAmount(tt.amount)
			if tt.wantErr && err == nil {
				t.Errorf("expected error for amount %v, got nil", tt.amount)
			}
			if !tt.wantErr && err != nil {
				t.Errorf("expected no error for amount %v, got %v", tt.amount, err)
			}
		})
	}
}

func TestValidateCurrency(t *testing.T) {
	tests := []struct {
		name     string
		currency string
		wantErr  bool
	}{
		{"CNY ok", "CNY", false},
		{"USD ok", "USD", false},
		{"empty error", "", true},
		{"too long error", "TOOLONGCUR", true},
	}

	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			err := validateCurrency(tt.currency)
			if tt.wantErr && err == nil {
				t.Errorf("expected error for currency %q, got nil", tt.currency)
			}
			if !tt.wantErr && err != nil {
				t.Errorf("expected no error for currency %q, got %v", tt.currency, err)
			}
		})
	}
}

func TestDedupeUintIDs(t *testing.T) {
	tests := []struct {
		name string
		in   []uint
		want []uint
	}{
		{"no duplicates", []uint{1, 2, 3}, []uint{1, 2, 3}},
		{"with duplicates", []uint{3, 1, 3, 2, 1}, []uint{3, 1, 2}},
		{"single repeated", []uint{7, 7, 7}, []uint{7}},
		{"empty", []uint{}, []uint{}},
		{"nil", nil, []uint{}},
	}

	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			got := dedupeUintIDs(tt.in)
			if len(got) != len(tt.want) {
				t.Fatalf("expected %v, got %v", tt.want, got)
			}
			for i := range got {
				if got[i] != tt.want[i] {
					t.Errorf("expected %v, got %v", tt.want, got)
					break
				}
			}
		})
	}
}
