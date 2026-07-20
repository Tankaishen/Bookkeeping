package category

import (
	"errors"
	"strconv"

	"bookkeeping/internal/common"

	"github.com/gin-gonic/gin"
)

// Handler handles HTTP requests for categories.
type Handler struct {
	svc *Service
}

// NewHandler creates a new category Handler.
func NewHandler(svc *Service) *Handler {
	return &Handler{svc: svc}
}

// RegisterRoutes registers category routes on the given router group.
// All routes require authentication.
func RegisterRoutes(r *gin.RouterGroup, h *Handler, authMW gin.HandlerFunc) {
	r.Use(authMW)
	{
		r.GET("", h.GetTree)
		r.POST("", h.Create)
		r.POST("/batch", h.BatchCreate)
		r.PUT("/:id", h.Update)
		r.DELETE("/:id", h.Delete)
	}
}

// GetTree returns the category tree for a ledger with optional type filter.
func (h *Handler) GetTree(c *gin.Context) {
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

	catType := c.Query("type")
	if catType != "" && catType != "income" && catType != "expense" {
		common.ErrorBadRequest(c, "type must be income or expense")
		return
	}

	tree, err := h.svc.GetTree(userID, ledgerID, catType)
	if err != nil {
		handleServiceError(c, err)
		return
	}

	common.Success(c, tree)
}

// Create handles category creation.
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

	var input CreateCategoryInput
	if err := c.ShouldBindJSON(&input); err != nil {
		common.ErrorBadRequest(c, "invalid request body: "+err.Error())
		return
	}

	cat, err := h.svc.Create(userID, ledgerID, input)
	if err != nil {
		handleServiceError(c, err)
		return
	}

	common.Success(c, cat)
}

// BatchCreate handles batch category creation.
func (h *Handler) BatchCreate(c *gin.Context) {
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

	var items []BatchCreateCategoryItem
	if err := c.ShouldBindJSON(&items); err != nil {
		common.ErrorBadRequest(c, "invalid request body: "+err.Error())
		return
	}

	cats, err := h.svc.BatchCreate(userID, ledgerID, items)
	if err != nil {
		handleServiceError(c, err)
		return
	}

	common.Success(c, cats)
}

// Update modifies a category by ID.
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

	categoryID, err := parseIDParam(c, "id")
	if err != nil {
		common.ErrorBadRequest(c, "invalid category id")
		return
	}

	var input UpdateCategoryInput
	if err := c.ShouldBindJSON(&input); err != nil {
		common.ErrorBadRequest(c, "invalid request body: "+err.Error())
		return
	}

	cat, err := h.svc.Update(userID, ledgerID, categoryID, input)
	if err != nil {
		handleServiceError(c, err)
		return
	}

	common.Success(c, cat)
}

// Delete removes a category by ID.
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

	categoryID, err := parseIDParam(c, "id")
	if err != nil {
		common.ErrorBadRequest(c, "invalid category id")
		return
	}

	if err := h.svc.Delete(userID, ledgerID, categoryID); err != nil {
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
	case errors.Is(err, common.ErrCategoryNotFound):
		common.ErrorNotFound(c, err.Error())
	case errors.Is(err, common.ErrCategoryHasChild):
		common.ErrorConflict(c, err.Error())
	case errors.Is(err, common.ErrCategoryHasBill):
		common.ErrorConflict(c, err.Error())
	case errors.Is(err, common.ErrCategoryMaxLevel):
		common.ErrorBadRequest(c, err.Error())
	default:
		common.ErrorInternal(c, "internal server error")
	}
}
