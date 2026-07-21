package bill

import (
	"errors"
	"fmt"
	"log"
	"strings"
	"time"

	"bookkeeping/internal/common"
	"bookkeeping/internal/models"
	"bookkeeping/pkg/storage"

	"gorm.io/gorm"
)

const (
	// dateLayout is the accepted bill date format.
	dateLayout = "2006-01-02"
	// maxAmount is the upper bound for a bill amount (decimal(12,2)).
	maxAmount = 9999999999.99
	// maxCurrencyLen is the maximum length of a currency code. ISO 4217 codes
	// are 3 characters; a small allowance is permitted.
	maxCurrencyLen = 5
)

var (
	// ErrInvalidInput indicates a validation failure on user input.
	ErrInvalidInput = errors.New("invalid input")
)

// Service handles bill business logic.
type Service struct {
	repo    *Repository
	storage *storage.Storage
}

// NewService creates a new bill Service.
func NewService(repo *Repository, st *storage.Storage) *Service {
	return &Service{repo: repo, storage: st}
}

// TransferInput holds the transfer details for a transfer-type bill.
type TransferInput struct {
	FromAccount  string  `json:"from_account"`
	ToAccount    string  `json:"to_account"`
	ExchangeRate float64 `json:"exchange_rate"`
}

// CreateBillInput holds the create bill request data.
type CreateBillInput struct {
	Type       string         `json:"type" binding:"required"`
	Amount     float64        `json:"amount"`
	Currency   string         `json:"currency"`
	CategoryID *uint          `json:"category_id"`
	Note       string         `json:"note"`
	BillDate   string         `json:"bill_date" binding:"required"`
	Source     string         `json:"source"`
	Transfer   *TransferInput `json:"transfer"`
}

// UpdateBillInput holds the update bill request data. Version is required for
// optimistic locking.
type UpdateBillInput struct {
	Version    int            `json:"version" binding:"required"`
	Type       *string        `json:"type"`
	Amount     *float64       `json:"amount"`
	Currency   *string        `json:"currency"`
	CategoryID *uint          `json:"category_id"`
	Note       *string        `json:"note"`
	BillDate   *string        `json:"bill_date"`
	Transfer   *TransferInput `json:"transfer"`
}

// BatchDeleteInput holds the batch delete request data.
type BatchDeleteInput struct {
	IDs []uint `json:"ids"`
}

// ListResult holds a paginated list of bills.
type ListResult struct {
	Items    []models.Bill `json:"items"`
	Total    int64         `json:"total"`
	Page     int           `json:"page"`
	PageSize int           `json:"page_size"`
}

// Create validates input, creates a bill (and its transfer record when the type
// is "transfer"), and logs the operation.
func (s *Service) Create(userID, ledgerID uint, input CreateBillInput) (*models.Bill, error) {
	if err := s.repo.CheckMembership(ledgerID, userID); err != nil {
		return nil, err
	}

	if err := validateBillType(input.Type); err != nil {
		return nil, err
	}
	if err := validateAmount(input.Amount); err != nil {
		return nil, err
	}

	currency := strings.TrimSpace(input.Currency)
	if currency == "" {
		currency = "CNY"
	}
	if err := validateCurrency(currency); err != nil {
		return nil, err
	}

	billDate, err := time.Parse(dateLayout, input.BillDate)
	if err != nil {
		return nil, fmt.Errorf("%w: bill_date must be in YYYY-MM-DD format", ErrInvalidInput)
	}

	source := strings.TrimSpace(input.Source)
	if source == "" {
		source = "manual"
	}

	bill := &models.Bill{
		LedgerID:   ledgerID,
		UserID:     userID,
		Type:       input.Type,
		Amount:     input.Amount,
		Currency:   currency,
		CategoryID: input.CategoryID,
		Note:       input.Note,
		BillDate:   billDate,
		Source:     source,
		Version:    1,
	}

	err = s.repo.DB().Transaction(func(tx *gorm.DB) error {
		if err := tx.Create(bill).Error; err != nil {
			return fmt.Errorf("failed to create bill: %w", err)
		}

		if bill.Type == "transfer" {
			transfer := buildTransfer(bill.ID, input.Transfer)
			if err := tx.Create(transfer).Error; err != nil {
				return fmt.Errorf("failed to create transfer: %w", err)
			}
		}
		return nil
	})
	if err != nil {
		return nil, err
	}

	s.logOperation(ledgerID, userID, "create", bill.ID)

	return s.repo.FindByID(bill.ID)
}

// Get returns a bill by ID after verifying membership and ledger ownership.
func (s *Service) Get(userID, ledgerID, billID uint) (*models.Bill, error) {
	if err := s.repo.CheckMembership(ledgerID, userID); err != nil {
		return nil, err
	}

	bill, err := s.repo.FindByID(billID)
	if err != nil {
		if errors.Is(err, gorm.ErrRecordNotFound) {
			return nil, common.ErrBillNotFound
		}
		return nil, fmt.Errorf("database error: %w", err)
	}

	if bill.LedgerID != ledgerID {
		return nil, common.ErrBillNotFound
	}

	return bill, nil
}

// Update validates input and applies changes to a bill using optimistic locking.
// Returns common.ErrBillVersionConflict (mapped to 409) when the version does
// not match.
func (s *Service) Update(userID, ledgerID, billID uint, input UpdateBillInput) (*models.Bill, error) {
	if err := s.repo.CheckMembership(ledgerID, userID); err != nil {
		return nil, err
	}

	bill, err := s.repo.FindByID(billID)
	if err != nil {
		if errors.Is(err, gorm.ErrRecordNotFound) {
			return nil, common.ErrBillNotFound
		}
		return nil, fmt.Errorf("database error: %w", err)
	}

	if bill.LedgerID != ledgerID {
		return nil, common.ErrBillNotFound
	}

	expectedVersion := input.Version

	// Apply changes.
	if input.Type != nil {
		if err := validateBillType(*input.Type); err != nil {
			return nil, err
		}
		bill.Type = *input.Type
	}
	if input.Amount != nil {
		if err := validateAmount(*input.Amount); err != nil {
			return nil, err
		}
		bill.Amount = *input.Amount
	}
	if input.Currency != nil {
		if err := validateCurrency(*input.Currency); err != nil {
			return nil, err
		}
		bill.Currency = *input.Currency
	}
	if input.CategoryID != nil {
		bill.CategoryID = input.CategoryID
	}
	if input.Note != nil {
		bill.Note = *input.Note
	}
	if input.BillDate != nil {
		billDate, err := time.Parse(dateLayout, *input.BillDate)
		if err != nil {
			return nil, fmt.Errorf("%w: bill_date must be in YYYY-MM-DD format", ErrInvalidInput)
		}
		bill.BillDate = billDate
	}

	err = s.repo.DB().Transaction(func(tx *gorm.DB) error {
		txRepo := &Repository{db: tx}
		if err := txRepo.UpdateWithVersion(bill, expectedVersion); err != nil {
			return err
		}

		// Keep the transfer record in sync with the bill type.
		if bill.Type == "transfer" {
			existing, findErr := txRepo.FindTransfer(bill.ID)
			if findErr != nil {
				if !errors.Is(findErr, gorm.ErrRecordNotFound) {
					return fmt.Errorf("database error: %w", findErr)
				}
				transfer := buildTransfer(bill.ID, input.Transfer)
				if err := tx.Create(transfer).Error; err != nil {
					return fmt.Errorf("failed to create transfer: %w", err)
				}
			} else {
				applyTransfer(existing, input.Transfer)
				if err := tx.Save(existing).Error; err != nil {
					return fmt.Errorf("failed to update transfer: %w", err)
				}
			}
		} else {
			// Bill is no longer a transfer: drop any existing transfer record.
			if err := tx.Where("bill_id = ?", bill.ID).Delete(&models.Transfer{}).Error; err != nil {
				return fmt.Errorf("failed to delete transfer: %w", err)
			}
		}
		return nil
	})
	if err != nil {
		if errors.Is(err, common.ErrBillVersionConflict) {
			return nil, common.ErrBillVersionConflict
		}
		return nil, err
	}

	s.logOperation(ledgerID, userID, "update", bill.ID)

	return s.repo.FindByID(bill.ID)
}

// List returns a paginated, filtered list of bills for a ledger.
func (s *Service) List(userID, ledgerID uint, f BillFilter) (*ListResult, error) {
	if err := s.repo.CheckMembership(ledgerID, userID); err != nil {
		return nil, err
	}

	bills, total, err := s.repo.List(ledgerID, f)
	if err != nil {
		return nil, fmt.Errorf("database error: %w", err)
	}

	page, pageSize := normalizePagination(f.Page, f.PageSize)
	return &ListResult{
		Items:    bills,
		Total:    total,
		Page:     page,
		PageSize: pageSize,
	}, nil
}

// SoftDelete soft-deletes a bill and logs the operation.
func (s *Service) SoftDelete(userID, ledgerID, billID uint) error {
	if err := s.repo.CheckMembership(ledgerID, userID); err != nil {
		return err
	}

	bill, err := s.repo.FindByID(billID)
	if err != nil {
		if errors.Is(err, gorm.ErrRecordNotFound) {
			return common.ErrBillNotFound
		}
		return fmt.Errorf("database error: %w", err)
	}

	if bill.LedgerID != ledgerID {
		return common.ErrBillNotFound
	}

	if err := s.repo.SoftDelete(billID); err != nil {
		return fmt.Errorf("failed to delete bill: %w", err)
	}

	s.logOperation(ledgerID, userID, "delete", billID)
	return nil
}

// BatchSoftDelete soft-deletes multiple bills at once. IDs that do not exist,
// are already soft-deleted, or belong to another ledger are skipped. Returns
// the number of bills actually soft-deleted.
func (s *Service) BatchSoftDelete(userID, ledgerID uint, ids []uint) (int, error) {
	if err := s.repo.CheckMembership(ledgerID, userID); err != nil {
		return 0, err
	}

	ids = dedupeUintIDs(ids)
	if len(ids) == 0 {
		return 0, fmt.Errorf("%w: ids must not be empty", ErrInvalidInput)
	}

	validIDs, err := s.repo.FindActiveIDsInLedger(ledgerID, ids)
	if err != nil {
		return 0, fmt.Errorf("database error: %w", err)
	}
	if len(validIDs) == 0 {
		return 0, nil
	}

	if err := s.repo.SoftDeleteMany(validIDs); err != nil {
		return 0, fmt.Errorf("failed to delete bills: %w", err)
	}

	for _, id := range validIDs {
		s.logOperation(ledgerID, userID, "delete", id)
	}
	return len(validIDs), nil
}

// dedupeUintIDs removes duplicate IDs while preserving first-seen order.
func dedupeUintIDs(ids []uint) []uint {
	seen := make(map[uint]struct{}, len(ids))
	result := make([]uint, 0, len(ids))
	for _, id := range ids {
		if _, ok := seen[id]; ok {
			continue
		}
		seen[id] = struct{}{}
		result = append(result, id)
	}
	return result
}

// Restore restores a soft-deleted bill and logs the operation.
func (s *Service) Restore(userID, ledgerID, billID uint) (*models.Bill, error) {
	if err := s.repo.CheckMembership(ledgerID, userID); err != nil {
		return nil, err
	}

	bill, err := s.repo.FindDeletedByID(billID)
	if err != nil {
		if errors.Is(err, gorm.ErrRecordNotFound) {
			return nil, common.ErrBillNotDeleted
		}
		return nil, fmt.Errorf("database error: %w", err)
	}

	if bill.LedgerID != ledgerID {
		return nil, common.ErrBillNotDeleted
	}

	if err := s.repo.Restore(billID); err != nil {
		return nil, fmt.Errorf("failed to restore bill: %w", err)
	}

	s.logOperation(ledgerID, userID, "restore", billID)

	return s.repo.FindByID(billID)
}

// ListTrash returns a paginated list of soft-deleted bills for a ledger.
func (s *Service) ListTrash(userID, ledgerID uint, page, pageSize int) (*ListResult, error) {
	if err := s.repo.CheckMembership(ledgerID, userID); err != nil {
		return nil, err
	}

	bills, total, err := s.repo.ListTrash(ledgerID, page, pageSize)
	if err != nil {
		return nil, fmt.Errorf("database error: %w", err)
	}

	page, pageSize = normalizePagination(page, pageSize)
	return &ListResult{
		Items:    bills,
		Total:    total,
		Page:     page,
		PageSize: pageSize,
	}, nil
}

// EmptyTrash permanently deletes all soft-deleted bills in a ledger and logs
// the operation. Attachment files are removed from storage before DB records.
func (s *Service) EmptyTrash(userID, ledgerID uint) error {
	if err := s.repo.CheckMembership(ledgerID, userID); err != nil {
		return err
	}

	// Collect attachment file URLs for all soft-deleted bills in this ledger.
	var attachments []models.BillAttachment
	s.repo.DB().
		Joins("JOIN bills ON bills.id = bill_attachments.bill_id").
		Where("bills.ledger_id = ? AND bills.deleted_at IS NOT NULL", ledgerID).
		Find(&attachments)

	// Delete files from storage (best-effort; log failures but continue).
	for _, att := range attachments {
		if err := s.storage.Delete(att.FileURL); err != nil {
			log.Printf("[empty-trash] failed to delete file %s: %v", att.FileURL, err)
		}
	}

	if err := s.repo.EmptyTrash(ledgerID); err != nil {
		return fmt.Errorf("failed to empty trash: %w", err)
	}

	s.logOperation(ledgerID, userID, "delete", 0)
	return nil
}

// --- Helpers ---

// logOperation writes an audit record to operation_logs. Failures are ignored
// so that they do not break the primary operation.
func (s *Service) logOperation(ledgerID, userID uint, action string, targetID uint) {
	log := &models.OperationLog{
		LedgerID:   ledgerID,
		UserID:     userID,
		Action:     action,
		TargetType: "bill",
		TargetID:   targetID,
		Detail:     "{}",
	}
	_ = s.repo.CreateLog(log)
}

// buildTransfer constructs a Transfer record from optional transfer input.
func buildTransfer(billID uint, input *TransferInput) *models.Transfer {
	transfer := &models.Transfer{
		BillID:       billID,
		ExchangeRate: 1,
	}
	if input != nil {
		applyTransfer(transfer, input)
	}
	return transfer
}

// applyTransfer copies fields from transfer input onto an existing transfer.
func applyTransfer(transfer *models.Transfer, input *TransferInput) {
	if input == nil {
		return
	}
	transfer.FromAccount = input.FromAccount
	transfer.ToAccount = input.ToAccount
	if input.ExchangeRate > 0 {
		transfer.ExchangeRate = input.ExchangeRate
	}
}

// validateBillType checks that the bill type is one of income, expense, transfer.
func validateBillType(billType string) error {
	if billType != "income" && billType != "expense" && billType != "transfer" {
		return fmt.Errorf("%w: type must be income, expense, or transfer", ErrInvalidInput)
	}
	return nil
}

// validateAmount checks that the amount is positive and within the allowed range.
func validateAmount(amount float64) error {
	if amount <= 0 {
		return fmt.Errorf("%w: amount must be greater than 0", ErrInvalidInput)
	}
	if amount > maxAmount {
		return fmt.Errorf("%w: amount exceeds maximum allowed value", ErrInvalidInput)
	}
	return nil
}

// validateCurrency checks that the currency code is non-empty and not too long.
func validateCurrency(currency string) error {
	if strings.TrimSpace(currency) == "" {
		return fmt.Errorf("%w: currency is required", ErrInvalidInput)
	}
	if len(currency) > maxCurrencyLen {
		return fmt.Errorf("%w: currency code is too long", ErrInvalidInput)
	}
	return nil
}
