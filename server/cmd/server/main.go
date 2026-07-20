package main

import (
	"fmt"
	"log"
	"net/http"
	"os"
	"path/filepath"
	"strings"

	"bookkeeping/config"
	"bookkeeping/internal/auth"
	"bookkeeping/internal/bill"
	"bookkeeping/internal/category"
	"bookkeeping/internal/common"
	"bookkeeping/internal/ledger"
	"bookkeeping/internal/models"
	"bookkeeping/internal/statistics"
	"bookkeeping/pkg/cron"
	"bookkeeping/pkg/storage"

	"github.com/gin-gonic/gin"
)

func main() {
	// Load configuration
	cfg, err := config.Load("config/config.yaml")
	if err != nil {
		log.Fatalf("Failed to load config: %v", err)
	}

	// Initialize database
	db, err := common.InitDB(cfg)
	if err != nil {
		log.Fatalf("Failed to initialize database: %v", err)
	}

	// Run auto-migration
	if err := models.AutoMigrate(db); err != nil {
		log.Fatalf("Failed to migrate database: %v", err)
	}

	// Set Gin mode
	gin.SetMode(cfg.Server.Mode)

	// Create Gin router
	r := gin.Default()

	// CORS middleware
	r.Use(corsMiddleware())

	// Health check endpoint
	r.GET("/health", func(c *gin.Context) {
		common.Success(c, gin.H{"status": "ok"})
	})

	// Auth module
	authRepo := auth.NewRepository(db)
	authSvc := auth.NewService(authRepo, cfg)
	authHandler := auth.NewHandler(authSvc)
	authMW := common.AuthMiddleware(cfg.JWT.Secret)

	apiV1 := r.Group("/api/v1")
	authGroup := apiV1.Group("/auth")
	auth.RegisterRoutes(authGroup, authHandler, authMW)

	// Ledger module
	ledgerRepo := ledger.NewRepository(db)
	ledgerSvc := ledger.NewService(ledgerRepo)
	ledgerHandler := ledger.NewHandler(ledgerSvc)
	ledgerGroup := apiV1.Group("/ledgers")
	ledger.RegisterRoutes(ledgerGroup, ledgerHandler, authMW)

	// Category module
	categoryRepo := category.NewRepository(db)
	categorySvc := category.NewService(categoryRepo)
	categoryHandler := category.NewHandler(categorySvc)
	categoryGroup := apiV1.Group("/ledgers/:ledgerId/categories")
	category.RegisterRoutes(categoryGroup, categoryHandler, authMW)

	// File storage (initialized before bill module so it can be injected)
	st, err := storage.New(cfg.Storage)
	if err != nil {
		log.Fatalf("Failed to initialize storage: %v", err)
	}

	// Bill module
	billRepo := bill.NewRepository(db)
	billSvc := bill.NewService(billRepo, st)
	billHandler := bill.NewHandler(billSvc)
	billGroup := apiV1.Group("/ledgers/:ledgerId/bills")
	bill.RegisterRoutes(billGroup, billHandler, authMW)

	// Statistics module
	statSvc := statistics.NewService(db)
	statHandler := statistics.NewHandler(statSvc)
	statGroup := apiV1.Group("/ledgers/:ledgerId/statistics")
	statistics.RegisterRoutes(statGroup, statHandler, authMW)

	// Bill attachment routes
	billAttHandler := bill.NewAttachmentHandler(billRepo, st, int64(cfg.Storage.MaxSizeMB))
	bill.RegisterAttachmentRoutes(billGroup, billAttHandler)

	// Serve uploaded files
	r.Static("/uploads", cfg.Storage.LocalPath)

	// Serve frontend static files in release mode (SPA)
	if gin.Mode() == gin.ReleaseMode {
		webDist := "../web/dist"
		if _, err := os.Stat(webDist); err == nil {
			r.Static("/assets", filepath.Join(webDist, "assets"))
			r.StaticFile("/favicon.ico", filepath.Join(webDist, "favicon.ico"))
			r.NoRoute(func(c *gin.Context) {
				path := c.Request.URL.Path
				if strings.HasPrefix(path, "/api/") || strings.HasPrefix(path, "/uploads/") {
					common.ErrorNotFound(c, "not found")
					return
				}
				c.File(filepath.Join(webDist, "index.html"))
			})
			log.Printf("Serving frontend from %s", webDist)
		}
	}

	// Start background cleanup cron job (purges bills deleted over 30 days)
	cron.StartCleanupJob(db, st)

	// Start server
	addr := fmt.Sprintf(":%d", cfg.Server.Port)
	log.Printf("Server starting on %s", addr)
	if err := http.ListenAndServe(addr, r); err != nil {
		log.Fatalf("Failed to start server: %v", err)
	}
}

func corsMiddleware() gin.HandlerFunc {
	return func(c *gin.Context) {
		c.Header("Access-Control-Allow-Origin", "*")
		c.Header("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS")
		c.Header("Access-Control-Allow-Headers", "Origin, Content-Type, Authorization")

		if c.Request.Method == "OPTIONS" {
			c.AbortWithStatus(http.StatusNoContent)
			return
		}

		c.Next()
	}
}
