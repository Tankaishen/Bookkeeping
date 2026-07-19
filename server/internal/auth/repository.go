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

// DB returns the underlying *gorm.DB instance for use in transactions.
func (r *Repository) DB() *gorm.DB {
	return r.db
}

// --- User ---

func (r *Repository) CreateUser(user *models.User) error {
	return r.db.Create(user).Error
}

// CreateUserTx creates a user using the provided transaction handle.
func (r *Repository) CreateUserTx(tx *gorm.DB, user *models.User) error {
	return tx.Create(user).Error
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

func (r *Repository) FindOAuthByUserID(userID uint) ([]models.UserOAuth, error) {
	var bindings []models.UserOAuth
	err := r.db.Where("user_id = ?", userID).Find(&bindings).Error
	if err != nil {
		return nil, err
	}
	return bindings, nil
}

func (r *Repository) DeleteOAuth(userID uint, provider string) error {
	result := r.db.Where("user_id = ? AND provider = ?", userID, provider).Delete(&models.UserOAuth{})
	if result.Error != nil {
		return result.Error
	}
	if result.RowsAffected == 0 {
		return gorm.ErrRecordNotFound
	}
	return nil
}

// --- Ledger ---

func (r *Repository) CreateLedger(ledger *models.Ledger) error {
	return r.db.Create(ledger).Error
}

// CreateLedgerTx creates a ledger using the provided transaction handle.
func (r *Repository) CreateLedgerTx(tx *gorm.DB, ledger *models.Ledger) error {
	return tx.Create(ledger).Error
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

// CreateLedgerMemberTx creates a ledger member using the provided transaction handle.
func (r *Repository) CreateLedgerMemberTx(tx *gorm.DB, member *models.LedgerMember) error {
	return tx.Create(member).Error
}

// --- Category ---

func (r *Repository) CreateCategory(category *models.Category) error {
	return r.db.Create(category).Error
}

// CreateCategoryTx creates a category using the provided transaction handle.
func (r *Repository) CreateCategoryTx(tx *gorm.DB, category *models.Category) error {
	return tx.Create(category).Error
}

func (r *Repository) CreateCategories(categories []models.Category) error {
	return r.db.Create(&categories).Error
}
