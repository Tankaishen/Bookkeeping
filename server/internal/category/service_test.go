package category

import (
	"testing"

	"bookkeeping/internal/models"
)

func uintPtr(v uint) *uint {
	return &v
}

func TestBuildTree(t *testing.T) {
	// 5 flat categories: 2 top-level, 3 children nested
	flat := []models.Category{
		{ID: 1, LedgerID: 1, Name: "Expense", Type: "expense", Level: 1, ParentID: nil, SortOrder: 1},
		{ID: 2, LedgerID: 1, Name: "Income", Type: "income", Level: 1, ParentID: nil, SortOrder: 2},
		{ID: 3, LedgerID: 1, Name: "Food", Type: "expense", Level: 2, ParentID: uintPtr(1), SortOrder: 1},
		{ID: 4, LedgerID: 1, Name: "Transport", Type: "expense", Level: 2, ParentID: uintPtr(1), SortOrder: 2},
		{ID: 5, LedgerID: 1, Name: "Lunch", Type: "expense", Level: 3, ParentID: uintPtr(3), SortOrder: 1},
	}

	tree := buildTree(flat)

	// Should have 2 top-level nodes
	if len(tree) != 2 {
		t.Fatalf("expected 2 top-level nodes, got %d", len(tree))
	}

	// First top-level: Expense (ID=1)
	expense := tree[0]
	if expense.ID != 1 || expense.Name != "Expense" {
		t.Fatalf("expected first top-level to be Expense (ID=1), got ID=%d Name=%s", expense.ID, expense.Name)
	}

	// Expense should have 2 children: Food, Transport
	if len(expense.Children) != 2 {
		t.Fatalf("expected Expense to have 2 children, got %d", len(expense.Children))
	}
	if expense.Children[0].ID != 3 || expense.Children[0].Name != "Food" {
		t.Errorf("expected first child to be Food (ID=3), got ID=%d Name=%s", expense.Children[0].ID, expense.Children[0].Name)
	}
	if expense.Children[1].ID != 4 || expense.Children[1].Name != "Transport" {
		t.Errorf("expected second child to be Transport (ID=4), got ID=%d Name=%s", expense.Children[1].ID, expense.Children[1].Name)
	}

	// Food should have 1 child: Lunch (level 3)
	food := expense.Children[0]
	if len(food.Children) != 1 {
		t.Fatalf("expected Food to have 1 child, got %d", len(food.Children))
	}
	if food.Children[0].ID != 5 || food.Children[0].Name != "Lunch" {
		t.Errorf("expected Food's child to be Lunch (ID=5), got ID=%d Name=%s", food.Children[0].ID, food.Children[0].Name)
	}

	// Second top-level: Income (ID=2) with no children
	income := tree[1]
	if income.ID != 2 || income.Name != "Income" {
		t.Fatalf("expected second top-level to be Income (ID=2), got ID=%d Name=%s", income.ID, income.Name)
	}
	if len(income.Children) != 0 {
		t.Errorf("expected Income to have 0 children, got %d", len(income.Children))
	}
}

func TestBuildTreeEmpty(t *testing.T) {
	tree := buildTree([]models.Category{})
	if len(tree) != 0 {
		t.Fatalf("expected empty tree, got %d nodes", len(tree))
	}
}

func TestValidateCategoryLevel(t *testing.T) {
	tests := []struct {
		name        string
		parentLevel int8
		wantErr     bool
	}{
		{"parent level 0 ok", 0, false},
		{"parent level 1 ok", 1, false},
		{"parent level 2 ok", 2, false},
		{"parent level 3 error", 3, true},
	}

	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			err := validateCategoryLevel(tt.parentLevel)
			if tt.wantErr && err == nil {
				t.Errorf("expected error for parent level %d, got nil", tt.parentLevel)
			}
			if !tt.wantErr && err != nil {
				t.Errorf("expected no error for parent level %d, got %v", tt.parentLevel, err)
			}
		})
	}
}
