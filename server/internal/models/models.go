package models

import (
	"time"

	"gorm.io/gorm"
)

// User represents a registered user.
type User struct {
	ID           uint      `json:"id" gorm:"primaryKey;autoIncrement"`
	Username     string    `json:"username" gorm:"type:varchar(50);uniqueIndex;not null"`
	Email        string    `json:"email" gorm:"type:varchar(100);uniqueIndex;not null"`
	PasswordHash string    `json:"-" gorm:"type:varchar(255)"`
	AvatarURL    string    `json:"avatar_url" gorm:"type:varchar(500)"`
	Status       int8      `json:"status" gorm:"type:tinyint;default:1"`
	CreatedAt    time.Time `json:"created_at"`
	UpdatedAt    time.Time `json:"updated_at"`
}

// UserOAuth represents a third-party OAuth binding for a user.
type UserOAuth struct {
	ID             uint      `json:"id" gorm:"primaryKey;autoIncrement"`
	UserID         uint      `json:"user_id" gorm:"index;not null"`
	Provider       string    `json:"provider" gorm:"type:varchar(20);not null;uniqueIndex:idx_provider_user"`
	ProviderUserID string    `json:"provider_user_id" gorm:"type:varchar(100);not null;uniqueIndex:idx_provider_user"`
	AccessToken    string    `json:"-" gorm:"type:varchar(500)"`
	RefreshToken   string    `json:"-" gorm:"type:varchar(500)"`
	CreatedAt      time.Time `json:"created_at"`
}

// Ledger represents a bookkeeping ledger (personal or shared).
type Ledger struct {
	ID        uint      `json:"id" gorm:"primaryKey;autoIncrement"`
	Name      string    `json:"name" gorm:"type:varchar(100);not null"`
	OwnerID   uint      `json:"owner_id" gorm:"index;not null"`
	Type      string    `json:"type" gorm:"type:varchar(20);not null"` // personal, shared
	CreatedAt time.Time `json:"created_at"`
	UpdatedAt time.Time `json:"updated_at"`
}

// LedgerMember represents a user's membership in a ledger.
type LedgerMember struct {
	ID       uint      `json:"id" gorm:"primaryKey;autoIncrement"`
	LedgerID uint      `json:"ledger_id" gorm:"not null;uniqueIndex:idx_ledger_user"`
	UserID   uint      `json:"user_id" gorm:"not null;uniqueIndex:idx_ledger_user"`
	Role     string    `json:"role" gorm:"type:varchar(20);not null"` // admin, member
	JoinedAt time.Time `json:"joined_at"`
}

// Category represents a bill category with up to 3 levels of hierarchy.
type Category struct {
	ID        uint       `json:"id" gorm:"primaryKey;autoIncrement"`
	LedgerID  uint       `json:"ledger_id" gorm:"not null;index:idx_ledger_parent;index:idx_ledger_type"`
	Name      string     `json:"name" gorm:"type:varchar(50);not null"`
	Icon      string     `json:"icon" gorm:"type:varchar(50)"`
	ParentID  *uint      `json:"parent_id" gorm:"index:idx_ledger_parent"`
	Level     int8       `json:"level" gorm:"type:tinyint;not null"`
	Type      string     `json:"type" gorm:"type:varchar(20);not null;index:idx_ledger_type"` // income, expense
	SortOrder int        `json:"sort_order" gorm:"default:0"`
	IsDefault int8       `json:"is_default" gorm:"type:tinyint;default:0"`
	CreatedAt time.Time  `json:"created_at"`
	Children  []Category `json:"children" gorm:"-"`
}

// Bill represents a financial transaction record.
type Bill struct {
	ID         uint           `json:"id" gorm:"primaryKey;autoIncrement"`
	LedgerID   uint           `json:"ledger_id" gorm:"not null;index:idx_bill_ledger_date;index:idx_bill_ledger_category"`
	UserID     uint           `json:"user_id" gorm:"not null;index:idx_bill_user_date"`
	Type       string         `json:"type" gorm:"type:varchar(20);not null"` // income, expense, transfer
	Amount     float64        `json:"amount" gorm:"type:decimal(12,2);not null"`
	Currency   string         `json:"currency" gorm:"type:varchar(10);default:'CNY'"`
	CategoryID *uint          `json:"category_id" gorm:"index:idx_bill_ledger_category"`
	Note       string         `json:"note" gorm:"type:varchar(500)"`
	BillDate   time.Time      `json:"bill_date" gorm:"type:date;not null;index:idx_bill_ledger_date;index:idx_bill_user_date"`
	Source     string         `json:"source" gorm:"type:varchar(20);default:'manual'"` // manual, ai, import
	Version    int            `json:"version" gorm:"default:1"`
	DeletedAt  gorm.DeletedAt `json:"deleted_at" gorm:"index:idx_bill_ledger_date"`
	CreatedAt  time.Time      `json:"created_at"`
	UpdatedAt  time.Time      `json:"updated_at"`

	// Preloads
	Category    *Category        `json:"category,omitempty" gorm:"foreignKey:CategoryID"`
	Attachments []BillAttachment `json:"attachments,omitempty" gorm:"foreignKey:BillID"`
	Transfer    *Transfer        `json:"transfer,omitempty" gorm:"foreignKey:BillID"`
}

// BillAttachment represents a file attachment on a bill.
type BillAttachment struct {
	ID        uint      `json:"id" gorm:"primaryKey;autoIncrement"`
	BillID    uint      `json:"bill_id" gorm:"index;not null"`
	FileURL   string    `json:"file_url" gorm:"type:varchar(500);not null"`
	FileName  string    `json:"file_name" gorm:"type:varchar(200)"`
	FileSize  int64     `json:"file_size" gorm:"type:bigint"`
	MimeType  string    `json:"mime_type" gorm:"type:varchar(100)"`
	CreatedAt time.Time `json:"created_at"`
}

// Transfer represents transfer details for a transfer-type bill.
type Transfer struct {
	ID           uint    `json:"id" gorm:"primaryKey;autoIncrement"`
	BillID       uint    `json:"bill_id" gorm:"uniqueIndex;not null"`
	FromAccount  string  `json:"from_account" gorm:"type:varchar(100)"`
	ToAccount    string  `json:"to_account" gorm:"type:varchar(100)"`
	ExchangeRate float64 `json:"exchange_rate" gorm:"type:decimal(10,6);default:1"`
}

// OperationLog records user operations for audit purposes.
type OperationLog struct {
	ID         uint      `json:"id" gorm:"primaryKey;autoIncrement"`
	LedgerID   uint      `json:"ledger_id" gorm:"index:idx_log_ledger_time"`
	UserID     uint      `json:"user_id"`
	Action     string    `json:"action" gorm:"type:varchar(20);not null"` // create, update, delete, restore
	TargetType string    `json:"target_type" gorm:"type:varchar(20)"`     // bill, category, ledger
	TargetID   uint      `json:"target_id"`
	Detail     string    `json:"detail" gorm:"type:json"`
	CreatedAt  time.Time `json:"created_at" gorm:"index:idx_log_ledger_time"`
}

// AutoMigrate runs GORM auto-migration for all models.
func AutoMigrate(db *gorm.DB) error {
	return db.AutoMigrate(
		&User{},
		&UserOAuth{},
		&Ledger{},
		&LedgerMember{},
		&Category{},
		&Bill{},
		&BillAttachment{},
		&Transfer{},
		&OperationLog{},
	)
}
