package ledger

import (
	"bookkeeping/internal/models"

	"gorm.io/gorm"
)

// Repository provides database access for ledger-related operations.
type Repository struct {
	db *gorm.DB
}

// NewRepository creates a new ledger Repository.
func NewRepository(db *gorm.DB) *Repository {
	return &Repository{db: db}
}

// DB returns the underlying *gorm.DB instance for use in transactions.
func (r *Repository) DB() *gorm.DB {
	return r.db
}

// --- Ledger CRUD ---

// Create inserts a new ledger record.
func (r *Repository) Create(ledger *models.Ledger) error {
	return r.db.Create(ledger).Error
}

// FindByID retrieves a ledger by its primary key.
func (r *Repository) FindByID(id uint) (*models.Ledger, error) {
	var ledger models.Ledger
	err := r.db.First(&ledger, id).Error
	if err != nil {
		return nil, err
	}
	return &ledger, nil
}

// Update saves changes to an existing ledger.
func (r *Repository) Update(ledger *models.Ledger) error {
	return r.db.Save(ledger).Error
}

// Delete removes a ledger by its primary key.
func (r *Repository) Delete(id uint) error {
	return r.db.Delete(&models.Ledger{}, id).Error
}

// FindByUserID retrieves all ledgers a user is a member of via JOIN on ledger_members.
func (r *Repository) FindByUserID(userID uint) ([]models.Ledger, error) {
	var ledgers []models.Ledger
	err := r.db.
		Joins("JOIN ledger_members ON ledger_members.ledger_id = ledgers.id").
		Where("ledger_members.user_id = ?", userID).
		Find(&ledgers).Error
	if err != nil {
		return nil, err
	}
	return ledgers, nil
}

// --- LedgerMember CRUD ---

// CreateMember inserts a new ledger member record.
func (r *Repository) CreateMember(member *models.LedgerMember) error {
	return r.db.Create(member).Error
}

// FindMember retrieves a specific member record by ledger and user.
func (r *Repository) FindMember(ledgerID, userID uint) (*models.LedgerMember, error) {
	var member models.LedgerMember
	err := r.db.Where("ledger_id = ? AND user_id = ?", ledgerID, userID).First(&member).Error
	if err != nil {
		return nil, err
	}
	return &member, nil
}

// FindMembers retrieves all members of a ledger.
func (r *Repository) FindMembers(ledgerID uint) ([]models.LedgerMember, error) {
	var members []models.LedgerMember
	err := r.db.Where("ledger_id = ?", ledgerID).Find(&members).Error
	if err != nil {
		return nil, err
	}
	return members, nil
}

// DeleteMember removes a specific member from a ledger.
func (r *Repository) DeleteMember(ledgerID, userID uint) error {
	return r.db.Where("ledger_id = ? AND user_id = ?", ledgerID, userID).Delete(&models.LedgerMember{}).Error
}

// DeleteMembers removes all members of a ledger.
func (r *Repository) DeleteMembers(ledgerID uint) error {
	return r.db.Where("ledger_id = ?", ledgerID).Delete(&models.LedgerMember{}).Error
}
