package bill

import (
	"errors"

	"bookkeeping/internal/common"
	"bookkeeping/internal/models"
	"bookkeeping/pkg/storage"

	"github.com/gin-gonic/gin"
	"gorm.io/gorm"
)

// AttachmentHandler handles HTTP requests for bill attachments.
type AttachmentHandler struct {
	repo    *Repository
	storage *storage.Storage
	maxSize int64
}

// NewAttachmentHandler creates a new AttachmentHandler.
func NewAttachmentHandler(repo *Repository, st *storage.Storage, maxSizeMB int64) *AttachmentHandler {
	return &AttachmentHandler{
		repo:    repo,
		storage: st,
		maxSize: maxSizeMB,
	}
}

// RegisterAttachmentRoutes registers attachment routes on the bills router group.
// All routes require authentication.
func RegisterAttachmentRoutes(r *gin.RouterGroup, h *AttachmentHandler, authMW gin.HandlerFunc) {
	r.Use(authMW)
	{
		r.POST("/:id/attachments", h.Upload)
		r.DELETE("/:id/attachments/:attachId", h.Delete)
	}
}

// Upload handles file upload for a bill attachment.
func (h *AttachmentHandler) Upload(c *gin.Context) {
	userID := common.GetUserID(c)
	if userID == 0 {
		common.ErrorUnauthorized(c, "unauthorized")
		return
	}

	ledgerID, err := parseIDParam(c, "ledgerId")
	if err != nil {
		common.ErrorBadRequest(c, "invalid ledger id")
		return
	}

	billID, err := parseIDParam(c, "id")
	if err != nil {
		common.ErrorBadRequest(c, "invalid bill id")
		return
	}

	// Verify membership.
	if err := h.repo.CheckMembership(ledgerID, userID); err != nil {
		if errors.Is(err, common.ErrNotLedgerMember) {
			common.ErrorForbidden(c, err.Error())
			return
		}
		common.ErrorInternal(c, "internal server error")
		return
	}

	// Verify bill exists and belongs to this ledger.
	bill, err := h.repo.FindByID(billID)
	if err != nil {
		if errors.Is(err, gorm.ErrRecordNotFound) {
			common.ErrorNotFound(c, "bill not found")
			return
		}
		common.ErrorInternal(c, "internal server error")
		return
	}
	if bill.LedgerID != ledgerID {
		common.ErrorNotFound(c, "bill not found")
		return
	}

	// Get uploaded file.
	file, header, err := c.Request.FormFile("file")
	if err != nil {
		common.ErrorBadRequest(c, "file is required")
		return
	}
	defer file.Close()

	// Validate file size and extension.
	if err := h.storage.ValidateFile(header, h.maxSize); err != nil {
		common.ErrorBadRequest(c, err.Error())
		return
	}

	// Save file to storage.
	url, err := h.storage.Save(file, header.Filename)
	if err != nil {
		common.ErrorInternal(c, "failed to save file")
		return
	}

	// Create attachment record.
	att := &models.BillAttachment{
		BillID:   billID,
		FileURL:  url,
		FileName: header.Filename,
		FileSize: header.Size,
		MimeType: header.Header.Get("Content-Type"),
	}

	if err := h.repo.CreateAttachment(att); err != nil {
		// Clean up saved file on DB failure.
		_ = h.storage.Delete(url)
		common.ErrorInternal(c, "failed to save attachment record")
		return
	}

	common.Success(c, att)
}

// Delete handles deletion of a bill attachment.
func (h *AttachmentHandler) Delete(c *gin.Context) {
	userID := common.GetUserID(c)
	if userID == 0 {
		common.ErrorUnauthorized(c, "unauthorized")
		return
	}

	ledgerID, err := parseIDParam(c, "ledgerId")
	if err != nil {
		common.ErrorBadRequest(c, "invalid ledger id")
		return
	}

	billID, err := parseIDParam(c, "id")
	if err != nil {
		common.ErrorBadRequest(c, "invalid bill id")
		return
	}

	attachID, err := parseIDParam(c, "attachId")
	if err != nil {
		common.ErrorBadRequest(c, "invalid attachment id")
		return
	}

	// Verify membership.
	if err := h.repo.CheckMembership(ledgerID, userID); err != nil {
		if errors.Is(err, common.ErrNotLedgerMember) {
			common.ErrorForbidden(c, err.Error())
			return
		}
		common.ErrorInternal(c, "internal server error")
		return
	}

	// Verify bill exists and belongs to this ledger.
	bill, err := h.repo.FindByID(billID)
	if err != nil {
		if errors.Is(err, gorm.ErrRecordNotFound) {
			common.ErrorNotFound(c, "bill not found")
			return
		}
		common.ErrorInternal(c, "internal server error")
		return
	}
	if bill.LedgerID != ledgerID {
		common.ErrorNotFound(c, "bill not found")
		return
	}

	// Find attachment and verify it belongs to this bill.
	att, err := h.repo.FindAttachment(attachID)
	if err != nil {
		if errors.Is(err, gorm.ErrRecordNotFound) {
			common.ErrorNotFound(c, "attachment not found")
			return
		}
		common.ErrorInternal(c, "internal server error")
		return
	}
	if att.BillID != billID {
		common.ErrorNotFound(c, "attachment not found")
		return
	}

	// Delete file from storage.
	if err := h.storage.Delete(att.FileURL); err != nil {
		common.ErrorInternal(c, "failed to delete file")
		return
	}

	// Delete attachment record.
	if err := h.repo.DeleteAttachment(attachID); err != nil {
		common.ErrorInternal(c, "failed to delete attachment record")
		return
	}

	common.Success(c, nil)
}
