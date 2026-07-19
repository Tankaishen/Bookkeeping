package ledger

import (
	"errors"
	"strconv"

	"bookkeeping/internal/common"

	"github.com/gin-gonic/gin"
)

// Handler handles HTTP requests for ledgers.
type Handler struct {
	svc *Service
}

// NewHandler creates a new ledger Handler.
func NewHandler(svc *Service) *Handler {
	return &Handler{svc: svc}
}

// RegisterRoutes registers ledger routes on the given router group.
// All routes require authentication.
func RegisterRoutes(r *gin.RouterGroup, h *Handler, authMW gin.HandlerFunc) {
	r.Use(authMW)
	{
		r.GET("", h.List)
		r.POST("", h.Create)
		r.GET("/:ledgerId", h.Get)
		r.PUT("/:ledgerId", h.Update)
		r.DELETE("/:ledgerId", h.Delete)
		r.GET("/:ledgerId/members", h.ListMembers)
		r.POST("/:ledgerId/members", h.AddMember)
		r.DELETE("/:ledgerId/members/:userId", h.RemoveMember)
	}
}

// Create handles ledger creation.
func (h *Handler) Create(c *gin.Context) {
	userID := common.GetUserID(c)
	if userID == 0 {
		common.ErrorUnauthorized(c, "unauthorized")
		return
	}

	var input CreateLedgerInput
	if err := c.ShouldBindJSON(&input); err != nil {
		common.ErrorBadRequest(c, "invalid request body: "+err.Error())
		return
	}

	ledger, err := h.svc.Create(userID, input)
	if err != nil {
		handleServiceError(c, err)
		return
	}

	common.Success(c, ledger)
}

// List returns all ledgers for the authenticated user.
func (h *Handler) List(c *gin.Context) {
	userID := common.GetUserID(c)
	if userID == 0 {
		common.ErrorUnauthorized(c, "unauthorized")
		return
	}

	ledgers, err := h.svc.List(userID)
	if err != nil {
		handleServiceError(c, err)
		return
	}

	common.Success(c, ledgers)
}

// Get returns a single ledger by ID.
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

	ledger, err := h.svc.Get(userID, ledgerID)
	if err != nil {
		handleServiceError(c, err)
		return
	}

	common.Success(c, ledger)
}

// Update modifies a ledger by ID.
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

	var input UpdateLedgerInput
	if err := c.ShouldBindJSON(&input); err != nil {
		common.ErrorBadRequest(c, "invalid request body: "+err.Error())
		return
	}

	ledger, err := h.svc.Update(userID, ledgerID, input)
	if err != nil {
		handleServiceError(c, err)
		return
	}

	common.Success(c, ledger)
}

// Delete removes a ledger by ID.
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

	if err := h.svc.Delete(userID, ledgerID); err != nil {
		handleServiceError(c, err)
		return
	}

	common.Success(c, nil)
}

// ListMembers returns all members of a ledger.
func (h *Handler) ListMembers(c *gin.Context) {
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

	members, err := h.svc.ListMembers(userID, ledgerID)
	if err != nil {
		handleServiceError(c, err)
		return
	}

	common.Success(c, members)
}

// AddMember adds a user to a ledger.
func (h *Handler) AddMember(c *gin.Context) {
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

	var input AddMemberInput
	if err := c.ShouldBindJSON(&input); err != nil {
		common.ErrorBadRequest(c, "invalid request body: "+err.Error())
		return
	}

	member, err := h.svc.AddMember(userID, ledgerID, input)
	if err != nil {
		handleServiceError(c, err)
		return
	}

	common.Success(c, member)
}

// RemoveMember removes a user from a ledger.
func (h *Handler) RemoveMember(c *gin.Context) {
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

	targetUserID, err := parseIDParam(c, "userId")
	if err != nil {
		common.ErrorBadRequest(c, "invalid user id")
		return
	}

	if err := h.svc.RemoveMember(userID, ledgerID, targetUserID); err != nil {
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
	case errors.Is(err, common.ErrLedgerNotFound):
		common.ErrorNotFound(c, err.Error())
	case errors.Is(err, common.ErrNotLedgerMember):
		common.ErrorForbidden(c, err.Error())
	case errors.Is(err, common.ErrNotLedgerAdmin):
		common.ErrorForbidden(c, err.Error())
	case errors.Is(err, common.ErrNotLedgerOwner):
		common.ErrorForbidden(c, err.Error())
	case errors.Is(err, ErrMemberExists):
		common.ErrorConflict(c, err.Error())
	case errors.Is(err, ErrCannotRemoveOwner):
		common.ErrorBadRequest(c, err.Error())
	default:
		common.ErrorInternal(c, "internal server error")
	}
}
