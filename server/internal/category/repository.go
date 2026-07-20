package category

import (
	"bookkeeping/internal/common"
	"bookkeeping/internal/models"

	"gorm.io/gorm"
)

// Repository provides database access for category-related operations.
type Repository struct {
	db *gorm.DB
}

// NewRepository creates a new category Repository.
func NewRepository(db *gorm.DB) *Repository {
	return &Repository{db: db}
}

// Create inserts a new category record.
func (r *Repository) Create(cat *models.Category) error {
	return r.db.Create(cat).Error
}

// BatchCreate inserts multiple category records in a single transaction.
func (r *Repository) BatchCreate(cats []*models.Category) error {
	return r.db.Create(&cats).Error
}

// FindByID retrieves a category by its primary key.
func (r *Repository) FindByID(id uint) (*models.Category, error) {
	var cat models.Category
	err := r.db.First(&cat, id).Error
	if err != nil {
		return nil, err
	}
	return &cat, nil
}

// Update saves changes to an existing category.
func (r *Repository) Update(cat *models.Category) error {
	return r.db.Save(cat).Error
}

// Delete removes a category by its primary key.
func (r *Repository) Delete(id uint) error {
	return r.db.Delete(&models.Category{}, id).Error
}

// FindByLedgerID retrieves all categories for a ledger, optionally filtered by type,
// ordered by sort_order.
func (r *Repository) FindByLedgerID(ledgerID uint, catType string) ([]models.Category, error) {
	var cats []models.Category
	query := r.db.Where("ledger_id = ?", ledgerID)
	if catType != "" {
		query = query.Where("type = ?", catType)
	}
	err := query.Order("sort_order ASC, id ASC").Find(&cats).Error
	if err != nil {
		return nil, err
	}
	return cats, nil
}

// HasChildren checks whether a category has any child categories.
func (r *Repository) HasChildren(id uint) (bool, error) {
	var count int64
	err := r.db.Model(&models.Category{}).Where("parent_id = ?", id).Count(&count).Error
	if err != nil {
		return false, err
	}
	return count > 0, nil
}

// HasBills checks whether a category has any associated bills.
func (r *Repository) HasBills(categoryID uint) (bool, error) {
	var count int64
	err := r.db.Model(&models.Bill{}).Where("category_id = ?", categoryID).Count(&count).Error
	if err != nil {
		return false, err
	}
	return count > 0, nil
}

// CheckMembership verifies that the given user is a member of the specified ledger.
func (r *Repository) CheckMembership(ledgerID, userID uint) error {
	var count int64
	err := r.db.Model(&models.LedgerMember{}).Where("ledger_id = ? AND user_id = ?", ledgerID, userID).Count(&count).Error
	if err != nil {
		return err
	}
	if count == 0 {
		return common.ErrNotLedgerMember
	}
	return nil
}
