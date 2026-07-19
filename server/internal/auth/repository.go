package auth

import (
	"bookkeeping/internal/models"

	"gorm.io/gorm"
)

// Repository provides database access for auth-related operations.
type Repository struct {
	db *gorm.DB
}

// NewRepository creates a new auth Repository.
func NewRepository(db *gorm.DB) *Repository {
	return &Repository{db: db}
}

// --- User ---

func (r *Repository) CreateUser(user *models.User) error {
	return r.db.Create(user).Error
}

func (r *Repository) FindUserByID(id uint) (*models.User, error) {
	var user models.User
	err := r.db.First(&user, id).Error
	if err != nil {
		return nil, err
	}
	return &user, nil
}

func (r *Repository) FindUserByUsername(username string) (*models.User, error) {
	var user models.User
	err := r.db.Where("username = ?", username).First(&user).Error
	if err != nil {
		return nil, err
	}
	return &user, nil
}

func (r *Repository) FindUserByEmail(email string) (*models.User, error) {
	var user models.User
	err := r.db.Where("email = ?", email).First(&user).Error
	if err != nil {
		return nil, err
	}
	return &user, nil
}

func (r *Repository) UpdateUser(user *models.User) error {
	return r.db.Save(user).Error
}

// --- UserOAuth ---

func (r *Repository) CreateUserOAuth(oauth *models.UserOAuth) error {
	return r.db.Create(oauth).Error
}

func (r *Repository) FindOAuthByProvider(provider, providerUserID string) (*models.UserOAuth, error) {
	var oauth models.UserOAuth
	err := r.db.Where("provider = ? AND provider_user_id = ?", provider, providerUserID).First(&oauth).Error
	if err != nil {
		return nil, err
	}
	return &oauth, nil
}

// --- Ledger ---

func (r *Repository) CreateLedger(ledger *models.Ledger) error {
	return r.db.Create(ledger).Error
}

func (r *Repository) FindLedgerByID(id uint) (*models.Ledger, error) {
	var ledger models.Ledger
	err := r.db.First(&ledger, id).Error
	if err != nil {
		return nil, err
	}
	return &ledger, nil
}

// --- LedgerMember ---

func (r *Repository) CreateLedgerMember(member *models.LedgerMember) error {
	return r.db.Create(member).Error
}

// --- Category ---

func (r *Repository) CreateCategory(category *models.Category) error {
	return r.db.Create(category).Error
}

func (r *Repository) CreateCategories(categories []models.Category) error {
	return r.db.Create(&categories).Error
}
