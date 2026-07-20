package auth

import (
	"errors"
	"log"

	"bookkeeping/internal/common"

	"github.com/gin-gonic/gin"
)

// Handler handles HTTP requests for authentication.
type Handler struct {
	svc *Service
}

// NewHandler creates a new auth Handler.
func NewHandler(svc *Service) *Handler {
	return &Handler{svc: svc}
}

// RegisterRoutes registers auth routes on the given router group.
func RegisterRoutes(r *gin.RouterGroup, h *Handler, authMW gin.HandlerFunc) {
	r.POST("/register", h.Register)
	r.POST("/login", h.Login)
	r.POST("/refresh", h.Refresh)

	// OAuth routes (public)
	r.GET("/oauth/:provider", h.OAuthRedirect)
	r.GET("/oauth/:provider/callback", h.OAuthCallback)

	protected := r.Group("")
	protected.Use(authMW)
	{
		protected.GET("/me", h.GetMe)
		protected.PUT("/me", h.UpdateMe)
		protected.PUT("/me/password", h.ChangePassword)
	}
}

// Register handles user registration.
func (h *Handler) Register(c *gin.Context) {
	var input RegisterInput
	if err := c.ShouldBindJSON(&input); err != nil {
		common.ErrorBadRequest(c, "invalid request body: "+err.Error())
		return
	}

	user, tokens, err := h.svc.Register(input)
	if err != nil {
		handleServiceError(c, err)
		return
	}

	common.Success(c, gin.H{
		"user":  user,
		"tokens": tokens,
	})
}

// Login handles user login.
func (h *Handler) Login(c *gin.Context) {
	var input LoginInput
	if err := c.ShouldBindJSON(&input); err != nil {
		common.ErrorBadRequest(c, "invalid request body: "+err.Error())
		return
	}

	user, tokens, err := h.svc.Login(input)
	if err != nil {
		handleServiceError(c, err)
		return
	}

	common.Success(c, gin.H{
		"user":  user,
		"tokens": tokens,
	})
}

// Refresh handles token refresh.
func (h *Handler) Refresh(c *gin.Context) {
	var input RefreshInput
	if err := c.ShouldBindJSON(&input); err != nil {
		common.ErrorBadRequest(c, "invalid request body: "+err.Error())
		return
	}

	tokens, err := h.svc.RefreshToken(input.RefreshToken)
	if err != nil {
		handleServiceError(c, err)
		return
	}

	common.Success(c, tokens)
}

// GetMe returns the authenticated user's profile.
func (h *Handler) GetMe(c *gin.Context) {
	userID := common.GetUserID(c)
	if userID == 0 {
		common.ErrorUnauthorized(c, "unauthorized")
		return
	}

	user, err := h.svc.GetProfile(userID)
	if err != nil {
		handleServiceError(c, err)
		return
	}

	common.Success(c, user)
}

// UpdateMe updates the authenticated user's profile.
func (h *Handler) UpdateMe(c *gin.Context) {
	userID := common.GetUserID(c)
	if userID == 0 {
		common.ErrorUnauthorized(c, "unauthorized")
		return
	}

	var input UpdateProfileInput
	if err := c.ShouldBindJSON(&input); err != nil {
		common.ErrorBadRequest(c, "invalid request body: "+err.Error())
		return
	}

	user, err := h.svc.UpdateProfile(userID, input)
	if err != nil {
		handleServiceError(c, err)
		return
	}

	common.Success(c, user)
}

// ChangePassword updates the authenticated user's password.
func (h *Handler) ChangePassword(c *gin.Context) {
	userID := common.GetUserID(c)
	if userID == 0 {
		common.ErrorUnauthorized(c, "unauthorized")
		return
	}

	var input ChangePasswordInput
	if err := c.ShouldBindJSON(&input); err != nil {
		common.ErrorBadRequest(c, "invalid request body: "+err.Error())
		return
	}

	if err := h.svc.ChangePassword(userID, input); err != nil {
		handleServiceError(c, err)
		return
	}

	common.Success(c, nil)
}

// handleServiceError maps service errors to appropriate HTTP responses.
func handleServiceError(c *gin.Context, err error) {
	switch {
	case errors.Is(err, ErrInvalidInput):
		common.ErrorBadRequest(c, err.Error())
	case errors.Is(err, ErrUserExists):
		common.ErrorConflict(c, err.Error())
	case errors.Is(err, ErrInvalidCreds):
		common.ErrorUnauthorized(c, err.Error())
	case errors.Is(err, ErrUserDisabled):
		common.ErrorForbidden(c, err.Error())
	case errors.Is(err, ErrInvalidToken):
		common.ErrorUnauthorized(c, err.Error())
	case errors.Is(err, ErrUnsupportedProvider):
		common.ErrorBadRequest(c, err.Error())
	case errors.Is(err, ErrOAuthFailed):
		common.Error(c, 502, 502, err.Error())
	default:
		log.Printf("[ERROR] unhandled service error: %v", err)
		common.ErrorInternal(c, "internal server error")
	}
}
