package auth

import (
	"crypto/rand"
	"encoding/hex"
	"fmt"
	"net/http"
	"net/url"

	"bookkeeping/internal/common"

	"github.com/gin-gonic/gin"
)

// OAuthRedirect builds the provider's authorize URL and redirects the user.
func (h *Handler) OAuthRedirect(c *gin.Context) {
	provider := c.Param("provider")

	// Generate CSRF state token
	stateBytes := make([]byte, 16)
	if _, err := rand.Read(stateBytes); err != nil {
		common.ErrorInternal(c, "failed to generate state")
		return
	}
	state := hex.EncodeToString(stateBytes)

	// Set state cookie for CSRF validation
	c.SetCookie("oauth_state", state, 600, "/", "", false, true)

	var redirectURL string
	switch provider {
	case "github":
		ghCfg := h.svc.cfg.OAuth.GitHub
		if ghCfg.ClientID == "" {
			common.ErrorInternal(c, "GitHub OAuth is not configured")
			return
		}
		params := url.Values{
			"client_id":    {ghCfg.ClientID},
			"redirect_uri": {ghCfg.RedirectURL},
			"scope":        {"user:email"},
			"state":        {state},
		}
		redirectURL = "https://github.com/login/oauth/authorize?" + params.Encode()

	case "wechat":
		wxCfg := h.svc.cfg.OAuth.WeChat
		if wxCfg.ClientID == "" {
			common.ErrorInternal(c, "WeChat OAuth is not configured")
			return
		}
		params := url.Values{
			"appid":         {wxCfg.ClientID},
			"redirect_uri":  {wxCfg.RedirectURL},
			"response_type": {"code"},
			"scope":         {"snsapi_login"},
			"state":         {state},
		}
		redirectURL = "https://open.weixin.qq.com/connect/qrconnect?" + params.Encode() + "#wechat_redirect"

	default:
		common.ErrorBadRequest(c, fmt.Sprintf("unsupported OAuth provider: %s", provider))
		return
	}

	c.Redirect(http.StatusFound, redirectURL)
}

// OAuthCallback handles the OAuth provider callback, exchanges the code for tokens,
// and returns a TokenResponse.
func (h *Handler) OAuthCallback(c *gin.Context) {
	provider := c.Param("provider")
	code := c.Query("code")

	if code == "" {
		common.ErrorBadRequest(c, "missing authorization code")
		return
	}

	// Validate CSRF state
	stateCookie, err := c.Cookie("oauth_state")
	if err != nil || stateCookie == "" {
		common.ErrorBadRequest(c, "missing oauth state cookie")
		return
	}
	stateParam := c.Query("state")
	if stateParam == "" || stateParam != stateCookie {
		common.ErrorBadRequest(c, "invalid oauth state")
		return
	}
	// Clear the state cookie after validation
	c.SetCookie("oauth_state", "", -1, "/", "", false, true)

	tokens, err := h.svc.HandleOAuthCallback(provider, code)
	if err != nil {
		handleServiceError(c, err)
		return
	}

	common.Success(c, tokens)
}
