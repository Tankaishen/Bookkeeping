package common

import "errors"

var (
	// Auth errors
	ErrUserNotFound       = errors.New("user not found")
	ErrUserExists         = errors.New("user already exists")
	ErrInvalidCredential  = errors.New("invalid credentials")
	ErrTokenExpired       = errors.New("token expired")
	ErrTokenInvalid       = errors.New("token invalid")

	// Ledger errors
	ErrLedgerNotFound  = errors.New("ledger not found")
	ErrNotLedgerMember = errors.New("not a member of this ledger")
	ErrNotLedgerAdmin  = errors.New("not an admin of this ledger")
	ErrNotLedgerOwner  = errors.New("not the owner of this ledger")

	// Category errors
	ErrCategoryNotFound = errors.New("category not found")
	ErrCategoryHasChild = errors.New("category has child categories")
	ErrCategoryHasBill  = errors.New("category has associated bills")
	ErrCategoryMaxLevel = errors.New("category exceeds maximum level of 3")

	// Bill errors
	ErrBillNotFound        = errors.New("bill not found")
	ErrBillVersionConflict = errors.New("bill version conflict")
	ErrBillNotDeleted      = errors.New("bill is not deleted")

	// File errors
	ErrFileTooLarge    = errors.New("file too large")
	ErrInvalidFileType = errors.New("invalid file type")
)
