package auth

import (
	"fmt"
	"net/http"
	"net/url"

	"bookkeeping/internal/common"

	"github.com/gin-gonic/gin"
)

// OAuthRedirect builds the provider's authorize URL and redirects the user.
func (h *Handler) OAuthRedirect(c *gin.Context) {
	provider := c.Param("provider")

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
			"state":         {"bookkeeping"},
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

	tokens, err := h.svc.HandleOAuthCallback(provider, code)
	if err != nil {
		handleServiceError(c, err)
		return
	}

	common.Success(c, tokens)
}
