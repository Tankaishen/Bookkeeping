package ledger

import (
	"errors"
	"fmt"
	"strings"
	"time"
	"unicode/utf8"

	"bookkeeping/internal/common"
	"bookkeeping/internal/models"

	"gorm.io/gorm"
)

var (
	ErrInvalidInput   = errors.New("invalid input")
	ErrMemberExists   = errors.New("user is already a member of this ledger")
	ErrCannotRemoveOwner = errors.New("cannot remove the ledger owner")
)

// Service handles ledger business logic.
type Service struct {
	repo *Repository
}

// NewService creates a new ledger Service.
func NewService(repo *Repository) *Service {
	return &Service{repo: repo}
}

// CreateLedgerInput holds the create ledger request data.
type CreateLedgerInput struct {
	Name string `json:"name" binding:"required"`
	Type string `json:"type"`
}

// UpdateLedgerInput holds the update ledger request data.
type UpdateLedgerInput struct {
	Name *string `json:"name"`
	Type *string `json:"type"`
}

// AddMemberInput holds the add member request data.
type AddMemberInput struct {
	UserID uint   `json:"user_id" binding:"required"`
	Role   string `json:"role"`
}

// Create validates input, creates a ledger, and adds the creator as admin member.
func (s *Service) Create(userID uint, input CreateLedgerInput) (*models.Ledger, error) {
	name := strings.TrimSpace(input.Name)
	if err := validateLedgerName(name); err != nil {
		return nil, err
	}

	ledgerType := input.Type
	if ledgerType == "" {
		ledgerType = "personal"
	}
	if ledgerType != "personal" && ledgerType != "shared" {
		return nil, fmt.Errorf("%w: type must be personal or shared", ErrInvalidInput)
	}

	ledger := &models.Ledger{
		Name:    name,
		OwnerID: userID,
		Type:    ledgerType,
	}

	err := s.repo.DB().Transaction(func(tx *gorm.DB) error {
		if err := tx.Create(ledger).Error; err != nil {
			return fmt.Errorf("failed to create ledger: %w", err)
		}
		member := &models.LedgerMember{
			LedgerID: ledger.ID,
			UserID:   userID,
			Role:     "admin",
			JoinedAt: time.Now(),
		}
		if err := tx.Create(member).Error; err != nil {
			return fmt.Errorf("failed to create admin member: %w", err)
		}
		return nil
	})
	if err != nil {
		return nil, err
	}

	return ledger, nil
}

// List returns all ledgers the user is a member of.
func (s *Service) List(userID uint) ([]models.Ledger, error) {
	return s.repo.FindByUserID(userID)
}

// Get returns a ledger by ID after verifying membership.
func (s *Service) Get(userID, ledgerID uint) (*models.Ledger, error) {
	ledger, err := s.repo.FindByID(ledgerID)
	if err != nil {
		if errors.Is(err, gorm.ErrRecordNotFound) {
			return nil, common.ErrLedgerNotFound
		}
		return nil, fmt.Errorf("database error: %w", err)
	}

	if err := s.checkMembership(ledgerID, userID); err != nil {
		return nil, err
	}

	return ledger, nil
}

// Update modifies a ledger after verifying admin role.
func (s *Service) Update(userID, ledgerID uint, input UpdateLedgerInput) (*models.Ledger, error) {
	ledger, err := s.repo.FindByID(ledgerID)
	if err != nil {
		if errors.Is(err, gorm.ErrRecordNotFound) {
			return nil, common.ErrLedgerNotFound
		}
		return nil, fmt.Errorf("database error: %w", err)
	}

	if err := s.checkAdmin(ledgerID, userID); err != nil {
		return nil, err
	}

	if input.Name != nil {
		name := strings.TrimSpace(*input.Name)
		if err := validateLedgerName(name); err != nil {
			return nil, err
		}
		ledger.Name = name
	}

	if input.Type != nil {
		if *input.Type != "personal" && *input.Type != "shared" {
			return nil, fmt.Errorf("%w: type must be personal or shared", ErrInvalidInput)
		}
		ledger.Type = *input.Type
	}

	if err := s.repo.Update(ledger); err != nil {
		return nil, fmt.Errorf("failed to update ledger: %w", err)
	}

	return ledger, nil
}

// Delete removes a ledger after verifying ownership. Deletes members first.
func (s *Service) Delete(userID, ledgerID uint) error {
	ledger, err := s.repo.FindByID(ledgerID)
	if err != nil {
		if errors.Is(err, gorm.ErrRecordNotFound) {
			return common.ErrLedgerNotFound
		}
		return fmt.Errorf("database error: %w", err)
	}

	if ledger.OwnerID != userID {
		return common.ErrNotLedgerOwner
	}

	return s.repo.DB().Transaction(func(tx *gorm.DB) error {
		if err := tx.Where("ledger_id = ?", ledgerID).Delete(&models.LedgerMember{}).Error; err != nil {
			return fmt.Errorf("failed to delete members: %w", err)
		}
		if err := tx.Delete(&models.Ledger{}, ledgerID).Error; err != nil {
			return fmt.Errorf("failed to delete ledger: %w", err)
		}
		return nil
	})
}

// ListMembers returns all members of a ledger after verifying membership.
func (s *Service) ListMembers(userID, ledgerID uint) ([]models.LedgerMember, error) {
	if _, err := s.repo.FindByID(ledgerID); err != nil {
		if errors.Is(err, gorm.ErrRecordNotFound) {
			return nil, common.ErrLedgerNotFound
		}
		return nil, fmt.Errorf("database error: %w", err)
	}

	if err := s.checkMembership(ledgerID, userID); err != nil {
		return nil, err
	}

	return s.repo.FindMembers(ledgerID)
}

// AddMember adds a user to a ledger after verifying admin role and non-existence.
func (s *Service) AddMember(userID, ledgerID uint, input AddMemberInput) (*models.LedgerMember, error) {
	if _, err := s.repo.FindByID(ledgerID); err != nil {
		if errors.Is(err, gorm.ErrRecordNotFound) {
			return nil, common.ErrLedgerNotFound
		}
		return nil, fmt.Errorf("database error: %w", err)
	}

	if err := s.checkAdmin(ledgerID, userID); err != nil {
		return nil, err
	}

	// Check if user is already a member
	_, err := s.repo.FindMember(ledgerID, input.UserID)
	if err == nil {
		return nil, ErrMemberExists
	}
	if !errors.Is(err, gorm.ErrRecordNotFound) {
		return nil, fmt.Errorf("database error: %w", err)
	}

	role := input.Role
	if role == "" {
		role = "member"
	}
	if role != "admin" && role != "member" {
		return nil, fmt.Errorf("%w: role must be admin or member", ErrInvalidInput)
	}

	member := &models.LedgerMember{
		LedgerID: ledgerID,
		UserID:   input.UserID,
		Role:     role,
		JoinedAt: time.Now(),
	}
	if err := s.repo.CreateMember(member); err != nil {
		return nil, fmt.Errorf("failed to add member: %w", err)
	}

	return member, nil
}

// RemoveMember removes a user from a ledger after verifying admin role.
// Cannot remove the ledger owner.
func (s *Service) RemoveMember(userID, ledgerID, targetUserID uint) error {
	ledger, err := s.repo.FindByID(ledgerID)
	if err != nil {
		if errors.Is(err, gorm.ErrRecordNotFound) {
			return common.ErrLedgerNotFound
		}
		return fmt.Errorf("database error: %w", err)
	}

	if err := s.checkAdmin(ledgerID, userID); err != nil {
		return err
	}

	if ledger.OwnerID == targetUserID {
		return ErrCannotRemoveOwner
	}

	// Verify target is a member
	_, err = s.repo.FindMember(ledgerID, targetUserID)
	if err != nil {
		if errors.Is(err, gorm.ErrRecordNotFound) {
			return common.ErrNotLedgerMember
		}
		return fmt.Errorf("database error: %w", err)
	}

	return s.repo.DeleteMember(ledgerID, targetUserID)
}

// --- Helpers ---

// checkMembership verifies that the user is a member of the ledger.
func (s *Service) checkMembership(ledgerID, userID uint) error {
	_, err := s.repo.FindMember(ledgerID, userID)
	if err != nil {
		if errors.Is(err, gorm.ErrRecordNotFound) {
			return common.ErrNotLedgerMember
		}
		return fmt.Errorf("database error: %w", err)
	}
	return nil
}

// checkAdmin verifies that the user is an admin of the ledger.
func (s *Service) checkAdmin(ledgerID, userID uint) error {
	member, err := s.repo.FindMember(ledgerID, userID)
	if err != nil {
		if errors.Is(err, gorm.ErrRecordNotFound) {
			return common.ErrNotLedgerAdmin
		}
		return fmt.Errorf("database error: %w", err)
	}
	if member.Role != "admin" {
		return common.ErrNotLedgerAdmin
	}
	return nil
}

// validateLedgerName checks that the ledger name is between 1 and 100 characters.
func validateLedgerName(name string) error {
	trimmed := strings.TrimSpace(name)
	if utf8.RuneCountInString(trimmed) == 0 {
		return fmt.Errorf("%w: ledger name is required", ErrInvalidInput)
	}
	if utf8.RuneCountInString(trimmed) > 100 {
		return fmt.Errorf("%w: ledger name must be at most 100 characters", ErrInvalidInput)
	}
	return nil
}
