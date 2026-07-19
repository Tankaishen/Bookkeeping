package common

import (
	"net/http"

	"github.com/gin-gonic/gin"
)

type Response struct {
	Code    int         `json:"code"`
	Message string      `json:"message"`
	Data    interface{} `json:"data"`
}

func Success(c *gin.Context, data interface{}) {
	c.JSON(http.StatusOK, Response{
		Code:    0,
		Message: "success",
		Data:    data,
	})
}

func Error(c *gin.Context, httpCode int, code int, msg string) {
	c.JSON(httpCode, Response{
		Code:    code,
		Message: msg,
	})
}

func ErrorBadRequest(c *gin.Context, msg string) {
	Error(c, http.StatusBadRequest, 400, msg)
}

func ErrorUnauthorized(c *gin.Context, msg string) {
	Error(c, http.StatusUnauthorized, 401, msg)
}

func ErrorForbidden(c *gin.Context, msg string) {
	Error(c, http.StatusForbidden, 403, msg)
}

func ErrorNotFound(c *gin.Context, msg string) {
	Error(c, http.StatusNotFound, 404, msg)
}

func ErrorConflict(c *gin.Context, msg string) {
	Error(c, http.StatusConflict, 409, msg)
}

func ErrorInternal(c *gin.Context, msg string) {
	Error(c, http.StatusInternalServerError, 500, msg)
}
