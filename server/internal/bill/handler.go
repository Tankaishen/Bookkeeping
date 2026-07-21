package bill

import (
	"errors"
	"strconv"
	"time"

	"bookkeeping/internal/common"

	"github.com/gin-gonic/gin"
)

// Handler handles HTTP requests for bills.
type Handler struct {
	svc *Service
}

// NewHandler creates a new bill Handler.
func NewHandler(svc *Service) *Handler {
	return &Handler{svc: svc}
}

// RegisterRoutes registers bill routes on the given router group.
// All routes require authentication.
//
// NOTE: the /trash routes are registered BEFORE /:id so that Gin's router does
// not treat "trash" as a value for the :id wildcard.
func RegisterRoutes(r *gin.RouterGroup, h *Handler, authMW gin.HandlerFunc) {
	r.Use(authMW)
	{
		r.GET("", h.List)
		r.POST("", h.Create)

		// Trash routes must come before /:id.
		r.GET("/trash", h.ListTrash)
		r.DELETE("/trash", h.EmptyTrash)

		// Batch route must come before /:id (same reason as /trash).
		r.DELETE("/batch", h.BatchDelete)

		r.GET("/:id", h.Get)
		r.PUT("/:id", h.Update)
		r.DELETE("/:id", h.Delete)
		r.POST("/:id/restore", h.Restore)
	}
}

// List returns a paginated, filtered list of bills.
func (h *Handler) List(c *gin.Context) {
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

	filter := BillFilter{
		Type:     c.Query("type"),
		Keyword:  c.Query("keyword"),
		Currency: c.Query("currency"),
	}

	if filter.Type != "" && filter.Type != "income" && filter.Type != "expense" && filter.Type != "transfer" {
		common.ErrorBadRequest(c, "type must be income, expense, or transfer")
		return
	}

	if catIDStr := c.Query("category_id"); catIDStr != "" {
		catID, err := strconv.ParseUint(catIDStr, 10, 64)
		if err != nil {
			common.ErrorBadRequest(c, "invalid category_id")
			return
		}
		id := uint(catID)
		filter.CategoryID = &id
	}

	if startStr := c.Query("start_date"); startStr != "" {
		start, err := time.Parse(dateLayout, startStr)
		if err != nil {
			common.ErrorBadRequest(c, "invalid start_date, expected YYYY-MM-DD")
			return
		}
		filter.StartDate = &start
	}

	if endStr := c.Query("end_date"); endStr != "" {
		end, err := time.Parse(dateLayout, endStr)
		if err != nil {
			common.ErrorBadRequest(c, "invalid end_date, expected YYYY-MM-DD")
			return
		}
		filter.EndDate = &end
	}

	filter.Page, _ = strconv.Atoi(c.DefaultQuery("page", "1"))
	filter.PageSize, _ = strconv.Atoi(c.DefaultQuery("page_size", "20"))

	result, err := h.svc.List(userID, ledgerID, filter)
	if err != nil {
		handleServiceError(c, err)
		return
	}

	common.Success(c, result)
}

// Create handles bill creation.
func (h *Handler) Create(c *gin.Context) {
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

	var input CreateBillInput
	if err := c.ShouldBindJSON(&input); err != nil {
		common.ErrorBadRequest(c, "invalid request body: "+err.Error())
		return
	}

	bill, err := h.svc.Create(userID, ledgerID, input)
	if err != nil {
		handleServiceError(c, err)
		return
	}

	common.Success(c, bill)
}

// Get returns a single bill by ID.
func (h *Handler) Get(c *gin.Context) {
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

	bill, err := h.svc.Get(userID, ledgerID, billID)
	if err != nil {
		handleServiceError(c, err)
		return
	}

	common.Success(c, bill)
}

// Update modifies a bill by ID using optimistic locking.
func (h *Handler) Update(c *gin.Context) {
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

	var input UpdateBillInput
	if err := c.ShouldBindJSON(&input); err != nil {
		common.ErrorBadRequest(c, "invalid request body: "+err.Error())
		return
	}

	bill, err := h.svc.Update(userID, ledgerID, billID, input)
	if err != nil {
		handleServiceError(c, err)
		return
	}

	common.Success(c, bill)
}

// Delete soft-deletes a bill by ID.
func (h *Handler) Delete(c *gin.Context) {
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

	if err := h.svc.SoftDelete(userID, ledgerID, billID); err != nil {
		handleServiceError(c, err)
		return
	}

	common.Success(c, nil)
}

// BatchDelete soft-deletes multiple bills by ID. IDs that are invalid or do
// not belong to the ledger are skipped.
func (h *Handler) BatchDelete(c *gin.Context) {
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

	var input BatchDeleteInput
	if err := c.ShouldBindJSON(&input); err != nil {
		common.ErrorBadRequest(c, "invalid request body: "+err.Error())
		return
	}

	if _, err := h.svc.BatchSoftDelete(userID, ledgerID, input.IDs); err != nil {
		handleServiceError(c, err)
		return
	}

	common.Success(c, nil)
}

// Restore restores a soft-deleted bill by ID.
func (h *Handler) Restore(c *gin.Context) {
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

	bill, err := h.svc.Restore(userID, ledgerID, billID)
	if err != nil {
		handleServiceError(c, err)
		return
	}

	common.Success(c, bill)
}

// ListTrash returns a paginated list of soft-deleted bills.
func (h *Handler) ListTrash(c *gin.Context) {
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

	page, _ := strconv.Atoi(c.DefaultQuery("page", "1"))
	pageSize, _ := strconv.Atoi(c.DefaultQuery("page_size", "20"))

	result, err := h.svc.ListTrash(userID, ledgerID, page, pageSize)
	if err != nil {
		handleServiceError(c, err)
		return
	}

	common.Success(c, result)
}

// EmptyTrash permanently deletes all soft-deleted bills in the ledger.
func (h *Handler) EmptyTrash(c *gin.Context) {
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

	if err := h.svc.EmptyTrash(userID, ledgerID); err != nil {
		handleServiceError(c, err)
		return
	}

	common.Success(c, nil)
}

// --- Helpers ---

// parseIDParam extracts and parses a uint path parameter.
func parseIDParam(c *gin.Context, param string) (uint, error) {
	idStr := c.Param(param)
	id, err := strconv.ParseUint(idStr, 10, 64)
	if err != nil {
		return 0, err
	}
	return uint(id), nil
}

// handleServiceError maps service errors to appropriate HTTP responses.
func handleServiceError(c *gin.Context, err error) {
	switch {
	case errors.Is(err, ErrInvalidInput):
		common.ErrorBadRequest(c, err.Error())
	case errors.Is(err, common.ErrNotLedgerMember):
		common.ErrorForbidden(c, err.Error())
	case errors.Is(err, common.ErrBillNotFound):
		common.ErrorNotFound(c, err.Error())
	case errors.Is(err, common.ErrBillNotDeleted):
		common.ErrorNotFound(c, err.Error())
	case errors.Is(err, common.ErrBillVersionConflict):
		common.ErrorConflict(c, err.Error())
	default:
		common.ErrorInternal(c, "internal server error")
	}
}
