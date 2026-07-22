package bill

import (
	"time"

	"bookkeeping/internal/common"
	"bookkeeping/internal/models"

	"gorm.io/gorm"
)

// Repository provides database access for bill-related operations.
type Repository struct {
	db *gorm.DB
}

// NewRepository creates a new bill Repository.
func NewRepository(db *gorm.DB) *Repository {
	return &Repository{db: db}
}

// DB returns the underlying *gorm.DB instance for use in transactions.
func (r *Repository) DB() *gorm.DB {
	return r.db
}

// BillFilter holds the optional filters for listing bills.
type BillFilter struct {
	Type       string
	CategoryID *uint
	StartDate  *time.Time
	EndDate    *time.Time
	Keyword    string
	Currency   string
	Page       int
	PageSize   int
}

// --- Bill CRUD ---

// Create inserts a new bill record.
func (r *Repository) Create(bill *models.Bill) error {
	return r.db.Create(bill).Error
}

// FindByID retrieves a bill by its primary key, preloading its relations.
// Soft-deleted bills are excluded by GORM's default scope.
func (r *Repository) FindByID(id uint) (*models.Bill, error) {
	var bill models.Bill
	err := r.db.
		Preload("Category").
		Preload("Attachments").
		Preload("Transfer").
		First(&bill, id).Error
	if err != nil {
		return nil, err
	}
	return &bill, nil
}

// Update saves changes to an existing bill.
func (r *Repository) Update(bill *models.Bill) error {
	return r.db.Save(bill).Error
}

// UpdateWithVersion performs an optimistic-locking update. It updates the bill
// only if its current version matches expectedVersion, and increments the
// version on success. Returns common.ErrBillVersionConflict if no rows were
// affected (i.e. the version did not match).
func (r *Repository) UpdateWithVersion(bill *models.Bill, expectedVersion int) error {
	result := r.db.Model(&models.Bill{}).
		Where("id = ? AND version = ?", bill.ID, expectedVersion).
		Updates(map[string]interface{}{
			"type":        bill.Type,
			"amount":      bill.Amount,
			"currency":    bill.Currency,
			"category_id": bill.CategoryID,
			"note":        bill.Note,
			"bill_date":   bill.BillDate,
			"source":      bill.Source,
			"version":     expectedVersion + 1,
		})
	if result.Error != nil {
		return result.Error
	}
	if result.RowsAffected == 0 {
		return common.ErrBillVersionConflict
	}
	bill.Version = expectedVersion + 1
	return nil
}

// SoftDelete marks a bill as deleted using GORM's soft-delete (sets deleted_at).
func (r *Repository) SoftDelete(id uint) error {
	return r.db.Delete(&models.Bill{}, id).Error
}

// SoftDeleteMany soft-deletes multiple bills by their primary keys.
func (r *Repository) SoftDeleteMany(ids []uint) error {
	return r.db.Delete(&models.Bill{}, ids).Error
}

// FindActiveIDsInLedger returns the subset of ids that belong to the given
// ledger and are not already soft-deleted.
func (r *Repository) FindActiveIDsInLedger(ledgerID uint, ids []uint) ([]uint, error) {
	var found []uint
	err := r.db.Model(&models.Bill{}).
		Where("ledger_id = ? AND id IN ?", ledgerID, ids).
		Pluck("id", &found).Error
	return found, err
}

// Restore clears the deleted_at timestamp of a soft-deleted bill.
func (r *Repository) Restore(id uint) error {
	return r.db.Unscoped().
		Model(&models.Bill{}).
		Where("id = ?", id).
		Update("deleted_at", nil).Error
}

// PermanentDelete removes a bill row permanently from the database, along with
// its related transfer and attachment records.
func (r *Repository) PermanentDelete(id uint) error {
	return r.db.Transaction(func(tx *gorm.DB) error {
		tx.Where("bill_id = ?", id).Delete(&models.Transfer{})
		tx.Where("bill_id = ?", id).Delete(&models.BillAttachment{})
		return tx.Unscoped().Delete(&models.Bill{}, id).Error
	})
}

// List retrieves bills for a ledger matching the given filter, with pagination,
// preloading the Category relation and ordered by bill_date DESC.
func (r *Repository) List(ledgerID uint, f BillFilter) ([]models.Bill, int64, error) {
	query := r.db.Model(&models.Bill{}).Where("ledger_id = ?", ledgerID)

	if f.Type != "" {
		query = query.Where("type = ?", f.Type)
	}
	if f.CategoryID != nil {
		ids := r.collectDescendantIDs(ledgerID, *f.CategoryID)
		query = query.Where("category_id IN ?", ids)
	}
	if f.StartDate != nil {
		query = query.Where("bill_date >= ?", *f.StartDate)
	}
	if f.EndDate != nil {
		query = query.Where("bill_date <= ?", *f.EndDate)
	}
	if f.Keyword != "" {
		query = query.Where("note LIKE ?", "%"+f.Keyword+"%")
	}
	if f.Currency != "" {
		query = query.Where("currency = ?", f.Currency)
	}

	var total int64
	if err := query.Count(&total).Error; err != nil {
		return nil, 0, err
	}

	page, pageSize := normalizePagination(f.Page, f.PageSize)
	offset := (page - 1) * pageSize

	var bills []models.Bill
	err := query.
		Preload("Category").
		Order("bill_date DESC, id DESC").
		Offset(offset).
		Limit(pageSize).
		Find(&bills).Error
	if err != nil {
		return nil, 0, err
	}
	return bills, total, nil
}

// ListTrash retrieves soft-deleted bills for a ledger with pagination.
func (r *Repository) ListTrash(ledgerID uint, page, pageSize int) ([]models.Bill, int64, error) {
	query := r.db.Unscoped().
		Model(&models.Bill{}).
		Where("ledger_id = ? AND deleted_at IS NOT NULL", ledgerID)

	var total int64
	if err := query.Count(&total).Error; err != nil {
		return nil, 0, err
	}

	page, pageSize = normalizePagination(page, pageSize)
	offset := (page - 1) * pageSize

	var bills []models.Bill
	err := query.
		Preload("Category").
		Order("deleted_at DESC, id DESC").
		Offset(offset).
		Limit(pageSize).
		Find(&bills).Error
	if err != nil {
		return nil, 0, err
	}
	return bills, total, nil
}

// EmptyTrash permanently deletes all soft-deleted bills in a ledger, along with
// their related transfer and attachment records.
func (r *Repository) EmptyTrash(ledgerID uint) error {
	return r.db.Transaction(func(tx *gorm.DB) error {
		var ids []uint
		tx.Unscoped().Model(&models.Bill{}).
			Where("ledger_id = ? AND deleted_at IS NOT NULL", ledgerID).
			Pluck("id", &ids)
		if len(ids) > 0 {
			tx.Where("bill_id IN ?", ids).Delete(&models.Transfer{})
			tx.Where("bill_id IN ?", ids).Delete(&models.BillAttachment{})
			tx.Unscoped().Where("id IN ?", ids).Delete(&models.Bill{})
		}
		return nil
	})
}

// FindDeletedByID retrieves a soft-deleted bill by its primary key.
func (r *Repository) FindDeletedByID(id uint) (*models.Bill, error) {
	var bill models.Bill
	err := r.db.Unscoped().
		Where("id = ? AND deleted_at IS NOT NULL", id).
		First(&bill).Error
	if err != nil {
		return nil, err
	}
	return &bill, nil
}

// FindExpiredBills retrieves soft-deleted bills whose deleted_at is before the
// given time. Used for permanent purge of old trash.
func (r *Repository) FindExpiredBills(before time.Time) ([]models.Bill, error) {
	var bills []models.Bill
	err := r.db.Unscoped().
		Where("deleted_at IS NOT NULL AND deleted_at < ?", before).
		Find(&bills).Error
	if err != nil {
		return nil, err
	}
	return bills, nil
}

// --- Transfer ---

// CreateTransfer inserts a new transfer record.
func (r *Repository) CreateTransfer(transfer *models.Transfer) error {
	return r.db.Create(transfer).Error
}

// UpdateTransfer saves changes to an existing transfer record.
func (r *Repository) UpdateTransfer(transfer *models.Transfer) error {
	return r.db.Save(transfer).Error
}

// DeleteTransfer removes a transfer record by its bill ID.
func (r *Repository) DeleteTransfer(billID uint) error {
	return r.db.Where("bill_id = ?", billID).Delete(&models.Transfer{}).Error
}

// FindTransfer retrieves a transfer record by its bill ID.
func (r *Repository) FindTransfer(billID uint) (*models.Transfer, error) {
	var transfer models.Transfer
	err := r.db.Where("bill_id = ?", billID).First(&transfer).Error
	if err != nil {
		return nil, err
	}
	return &transfer, nil
}

// --- Attachments ---

// CreateAttachment inserts a new bill attachment record.
func (r *Repository) CreateAttachment(att *models.BillAttachment) error {
	return r.db.Create(att).Error
}

// DeleteAttachment removes a bill attachment by its primary key.
func (r *Repository) DeleteAttachment(id uint) error {
	return r.db.Delete(&models.BillAttachment{}, id).Error
}

// FindAttachment retrieves a bill attachment by its primary key.
func (r *Repository) FindAttachment(id uint) (*models.BillAttachment, error) {
	var att models.BillAttachment
	err := r.db.First(&att, id).Error
	if err != nil {
		return nil, err
	}
	return &att, nil
}

// DeleteAttachmentsByBillID removes all attachments belonging to a bill.
func (r *Repository) DeleteAttachmentsByBillID(billID uint) error {
	return r.db.Where("bill_id = ?", billID).Delete(&models.BillAttachment{}).Error
}

// --- Operation Log ---

// CreateLog inserts a new operation log record.
func (r *Repository) CreateLog(log *models.OperationLog) error {
	return r.db.Create(log).Error
}

// --- Membership ---

// CheckMembership verifies that the given user is a member of the specified ledger.
func (r *Repository) CheckMembership(ledgerID, userID uint) error {
	var count int64
	err := r.db.Model(&models.LedgerMember{}).
		Where("ledger_id = ? AND user_id = ?", ledgerID, userID).
		Count(&count).Error
	if err != nil {
		return err
	}
	if count == 0 {
		return common.ErrNotLedgerMember
	}
	return nil
}

// --- Helpers ---

// collectDescendantIDs returns the given category ID along with all its
// descendant IDs (up to 3 levels deep) within the specified ledger.
func (r *Repository) collectDescendantIDs(ledgerID uint, categoryID uint) []uint {
	ids := []uint{categoryID}
	currentLevel := []uint{categoryID}

	for i := 0; i < 3; i++ {
		var childIDs []uint
		r.db.Model(&models.Category{}).
			Where("ledger_id = ? AND parent_id IN ?", ledgerID, currentLevel).
			Pluck("id", &childIDs)
		if len(childIDs) == 0 {
			break
		}
		ids = append(ids, childIDs...)
		currentLevel = childIDs
	}

	return ids
}

// normalizePagination clamps page and pageSize to sane defaults.
func normalizePagination(page, pageSize int) (int, int) {
	if page < 1 {
		page = 1
	}
	if pageSize < 1 {
		pageSize = 20
	}
	if pageSize > 100 {
		pageSize = 100
	}
	return page, pageSize
}
