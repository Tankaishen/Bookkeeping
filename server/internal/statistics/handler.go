package statistics

import (
	"errors"
	"strconv"

	"bookkeeping/internal/common"

	"github.com/gin-gonic/gin"
)

// Handler handles HTTP requests for statistics.
type Handler struct {
	svc *Service
}

// NewHandler creates a new statistics Handler.
func NewHandler(svc *Service) *Handler {
	return &Handler{svc: svc}
}

// RegisterRoutes registers statistics routes on the given router group.
// All routes require authentication.
func RegisterRoutes(r *gin.RouterGroup, h *Handler, authMW gin.HandlerFunc) {
	r.Use(authMW)
	{
		r.GET("/summary", h.Summary)
		r.GET("/by-category", h.ByCategory)
		r.GET("/trend", h.Trend)
		r.GET("/compare", h.Compare)
		r.GET("/top", h.Top)
	}
}

// Summary returns total income, expense, and balance.
func (h *Handler) Summary(c *gin.Context) {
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

	var q StatQuery
	if err := c.ShouldBindQuery(&q); err != nil {
		common.ErrorBadRequest(c, "invalid query parameters")
		return
	}

	result, err := h.svc.Summary(userID, ledgerID, q)
	if err != nil {
		handleServiceError(c, err)
		return
	}

	common.Success(c, result)
}

// ByCategory returns spending/income grouped by category.
func (h *Handler) ByCategory(c *gin.Context) {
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

	var q StatQuery
	if err := c.ShouldBindQuery(&q); err != nil {
		common.ErrorBadRequest(c, "invalid query parameters")
		return
	}

	result, err := h.svc.ByCategory(userID, ledgerID, q)
	if err != nil {
		handleServiceError(c, err)
		return
	}

	common.Success(c, result)
}

// Trend returns income and expense aggregated by time period.
func (h *Handler) Trend(c *gin.Context) {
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

	var q StatQuery
	if err := c.ShouldBindQuery(&q); err != nil {
		common.ErrorBadRequest(c, "invalid query parameters")
		return
	}

	result, err := h.svc.Trend(userID, ledgerID, q)
	if err != nil {
		handleServiceError(c, err)
		return
	}

	common.Success(c, result)
}

// Compare returns monthly income vs expense comparison.
func (h *Handler) Compare(c *gin.Context) {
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

	var q StatQuery
	if err := c.ShouldBindQuery(&q); err != nil {
		common.ErrorBadRequest(c, "invalid query parameters")
		return
	}

	result, err := h.svc.Compare(userID, ledgerID, q)
	if err != nil {
		handleServiceError(c, err)
		return
	}

	common.Success(c, result)
}

// Top returns the top N categories by total amount.
func (h *Handler) Top(c *gin.Context) {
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

	var q StatQuery
	if err := c.ShouldBindQuery(&q); err != nil {
		common.ErrorBadRequest(c, "invalid query parameters")
		return
	}

	result, err := h.svc.Top(userID, ledgerID, q)
	if err != nil {
		handleServiceError(c, err)
		return
	}

	common.Success(c, result)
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
	case errors.Is(err, common.ErrNotLedgerMember):
		common.ErrorForbidden(c, err.Error())
	default:
		common.ErrorInternal(c, "internal server error")
	}
}
