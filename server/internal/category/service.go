package category

import (
	"errors"
	"fmt"
	"strings"
	"unicode/utf8"

	"bookkeeping/internal/common"
	"bookkeeping/internal/models"

	"gorm.io/gorm"
)

var (
	ErrInvalidInput = errors.New("invalid input")
)

// Service handles category business logic.
type Service struct {
	repo *Repository
}

// NewService creates a new category Service.
func NewService(repo *Repository) *Service {
	return &Service{repo: repo}
}

// CreateCategoryInput holds the create category request data.
type CreateCategoryInput struct {
	Name     string `json:"name" binding:"required"`
	Type     string `json:"type" binding:"required"`
	Icon     string `json:"icon"`
	ParentID *uint  `json:"parent_id"`
	SortOrder int   `json:"sort_order"`
}

// UpdateCategoryInput holds the update category request data.
type UpdateCategoryInput struct {
	Name      *string `json:"name"`
	Icon      *string `json:"icon"`
	SortOrder *int    `json:"sort_order"`
}

// GetTree returns the category tree for a ledger, optionally filtered by type.
func (s *Service) GetTree(userID, ledgerID uint, catType string) ([]models.Category, error) {
	if err := s.repo.CheckMembership(ledgerID, userID); err != nil {
		return nil, err
	}

	flat, err := s.repo.FindByLedgerID(ledgerID, catType)
	if err != nil {
		return nil, fmt.Errorf("failed to fetch categories: %w", err)
	}
	tree := buildTree(flat)
	return tree, nil
}

// Create validates input and creates a new category.
func (s *Service) Create(userID, ledgerID uint, input CreateCategoryInput) (*models.Category, error) {
	if err := s.repo.CheckMembership(ledgerID, userID); err != nil {
		return nil, err
	}

	// Validate type
	if input.Type != "income" && input.Type != "expense" {
		return nil, fmt.Errorf("%w: type must be income or expense", ErrInvalidInput)
	}

	// Validate name
	name := strings.TrimSpace(input.Name)
	if err := validateCategoryName(name); err != nil {
		return nil, err
	}

	level := int8(1)

	// If parent is specified, validate it
	if input.ParentID != nil {
		parent, err := s.repo.FindByID(*input.ParentID)
		if err != nil {
			if errors.Is(err, gorm.ErrRecordNotFound) {
				return nil, common.ErrCategoryNotFound
			}
			return nil, fmt.Errorf("database error: %w", err)
		}

		// Parent must belong to the same ledger
		if parent.LedgerID != ledgerID {
			return nil, fmt.Errorf("%w: parent category does not belong to this ledger", ErrInvalidInput)
		}

		// Child category type must match parent type
		if parent.Type != input.Type {
			return nil, fmt.Errorf("%w: child category type must match parent type", ErrInvalidInput)
		}

		// Validate level constraint
		if err := validateCategoryLevel(parent.Level); err != nil {
			return nil, err
		}

		level = parent.Level + 1
	}

	cat := &models.Category{
		LedgerID:  ledgerID,
		Name:      name,
		Icon:      input.Icon,
		ParentID:  input.ParentID,
		Level:     level,
		Type:      input.Type,
		SortOrder: input.SortOrder,
	}

	if err := s.repo.Create(cat); err != nil {
		return nil, fmt.Errorf("failed to create category: %w", err)
	}

	return cat, nil
}

// BatchCreateCategoryItem holds a single item in a batch create request.
type BatchCreateCategoryItem struct {
	Name      string `json:"name" binding:"required"`
	Type      string `json:"type" binding:"required"`
	Icon      string `json:"icon"`
	ParentID  *uint  `json:"parent_id"`
	SortOrder int    `json:"sort_order"`
}

// BatchCreate validates and creates multiple categories at once.
func (s *Service) BatchCreate(userID, ledgerID uint, items []BatchCreateCategoryItem) ([]*models.Category, error) {
	if err := s.repo.CheckMembership(ledgerID, userID); err != nil {
		return nil, err
	}

	if len(items) == 0 {
		return nil, fmt.Errorf("%w: at least one category is required", ErrInvalidInput)
	}
	if len(items) > 50 {
		return nil, fmt.Errorf("%w: cannot create more than 50 categories at once", ErrInvalidInput)
	}

	var cats []*models.Category
	for i, item := range items {
		// Validate type
		if item.Type != "income" && item.Type != "expense" {
			return nil, fmt.Errorf("%w: item %d: type must be income or expense", ErrInvalidInput, i+1)
		}

		// Validate name
		name := strings.TrimSpace(item.Name)
		if err := validateCategoryName(name); err != nil {
			return nil, fmt.Errorf("%w: item %d: %s", ErrInvalidInput, i+1, err.Error())
		}

		level := int8(1)

		// If parent is specified, validate it
		if item.ParentID != nil {
			parent, err := s.repo.FindByID(*item.ParentID)
			if err != nil {
				if errors.Is(err, gorm.ErrRecordNotFound) {
					return nil, fmt.Errorf("%w: item %d: parent category not found", ErrInvalidInput, i+1)
				}
				return nil, fmt.Errorf("database error: %w", err)
			}

			if parent.LedgerID != ledgerID {
				return nil, fmt.Errorf("%w: item %d: parent category does not belong to this ledger", ErrInvalidInput, i+1)
			}

			if parent.Type != item.Type {
				return nil, fmt.Errorf("%w: item %d: child category type must match parent type", ErrInvalidInput, i+1)
			}

			if err := validateCategoryLevel(parent.Level); err != nil {
				return nil, fmt.Errorf("%w: item %d: %s", ErrInvalidInput, i+1, err.Error())
			}

			level = parent.Level + 1
		}

		cats = append(cats, &models.Category{
			LedgerID:  ledgerID,
			Name:      name,
			Icon:      item.Icon,
			ParentID:  item.ParentID,
			Level:     level,
			Type:      item.Type,
			SortOrder: item.SortOrder,
		})
	}

	if err := s.repo.BatchCreate(cats); err != nil {
		return nil, fmt.Errorf("failed to batch create categories: %w", err)
	}

	return cats, nil
}

// Update modifies a category's name, icon, or sort_order.
func (s *Service) Update(userID, ledgerID, categoryID uint, input UpdateCategoryInput) (*models.Category, error) {
	if err := s.repo.CheckMembership(ledgerID, userID); err != nil {
		return nil, err
	}

	cat, err := s.repo.FindByID(categoryID)
	if err != nil {
		if errors.Is(err, gorm.ErrRecordNotFound) {
			return nil, common.ErrCategoryNotFound
		}
		return nil, fmt.Errorf("database error: %w", err)
	}

	if cat.LedgerID != ledgerID {
		return nil, common.ErrCategoryNotFound
	}

	if input.Name != nil {
		name := strings.TrimSpace(*input.Name)
		if err := validateCategoryName(name); err != nil {
			return nil, err
		}
		cat.Name = name
	}

	if input.Icon != nil {
		cat.Icon = *input.Icon
	}

	if input.SortOrder != nil {
		cat.SortOrder = *input.SortOrder
	}

	if err := s.repo.Update(cat); err != nil {
		return nil, fmt.Errorf("failed to update category: %w", err)
	}

	return cat, nil
}

// Delete removes a category after checking it has no children and no bills.
func (s *Service) Delete(userID, ledgerID, categoryID uint) error {
	if err := s.repo.CheckMembership(ledgerID, userID); err != nil {
		return err
	}

	cat, err := s.repo.FindByID(categoryID)
	if err != nil {
		if errors.Is(err, gorm.ErrRecordNotFound) {
			return common.ErrCategoryNotFound
		}
		return fmt.Errorf("database error: %w", err)
	}

	if cat.LedgerID != ledgerID {
		return common.ErrCategoryNotFound
	}

	hasChildren, err := s.repo.HasChildren(categoryID)
	if err != nil {
		return fmt.Errorf("database error: %w", err)
	}
	if hasChildren {
		return common.ErrCategoryHasChild
	}

	hasBills, err := s.repo.HasBills(categoryID)
	if err != nil {
		return fmt.Errorf("database error: %w", err)
	}
	if hasBills {
		return common.ErrCategoryHasBill
	}

	if err := s.repo.Delete(categoryID); err != nil {
		return fmt.Errorf("failed to delete category: %w", err)
	}

	return nil
}

// --- Helpers ---

// buildTree converts a flat list of categories into a nested tree structure.
// Top-level categories have ParentID == nil. Uses recursive bottom-up assembly
// so that nested children are correctly included.
func buildTree(flat []models.Category) []models.Category {
	// Index by ID for quick lookup
	index := make(map[uint]*models.Category, len(flat))
	for i := range flat {
		index[flat[i].ID] = &flat[i]
	}

	// Group child IDs by parent ID, preserving order
	childrenOf := make(map[uint][]uint)
	var rootIDs []uint
	for i := range flat {
		if flat[i].ParentID == nil {
			rootIDs = append(rootIDs, flat[i].ID)
		} else {
			childrenOf[*flat[i].ParentID] = append(childrenOf[*flat[i].ParentID], flat[i].ID)
		}
	}

	// Recursively build subtree for a given category ID
	var build func(id uint) models.Category
	build = func(id uint) models.Category {
		cat := *index[id]
		children := []models.Category{}
		for _, childID := range childrenOf[id] {
			children = append(children, build(childID))
		}
		cat.Children = children
		return cat
	}

	roots := []models.Category{}
	for _, id := range rootIDs {
		roots = append(roots, build(id))
	}
	return roots
}

// validateCategoryLevel checks that a parent's level allows adding a child.
// Maximum depth is 3 levels, so parent level must be < 3.
func validateCategoryLevel(parentLevel int8) error {
	if parentLevel >= 3 {
		return common.ErrCategoryMaxLevel
	}
	return nil
}

// validateCategoryName checks that the category name is between 1 and 50 characters.
func validateCategoryName(name string) error {
	if utf8.RuneCountInString(name) == 0 {
		return fmt.Errorf("%w: category name is required", ErrInvalidInput)
	}
	if utf8.RuneCountInString(name) > 50 {
		return fmt.Errorf("%w: category name must be at most 50 characters", ErrInvalidInput)
	}
	return nil
}
