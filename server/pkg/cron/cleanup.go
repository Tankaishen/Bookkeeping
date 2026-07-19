package cron

import (
	"log"
	"time"

	"bookkeeping/internal/bill"
	"bookkeeping/internal/models"
	"bookkeeping/pkg/storage"

	"github.com/robfig/cron/v3"
	"gorm.io/gorm"
)

// StartCleanupJob creates and starts a cron scheduler that permanently deletes
// bills that have been soft-deleted for more than 30 days. It runs daily at 2:00 AM.
func StartCleanupJob(db *gorm.DB, st *storage.Storage) {
	c := cron.New()

	_, err := c.AddFunc("0 2 * * *", func() {
		cleanupExpiredBills(db, st)
	})
	if err != nil {
		log.Printf("[cron] failed to register cleanup job: %v", err)
		return
	}

	c.Start()
	log.Printf("[cron] cleanup job scheduled: daily at 02:00, purging bills deleted over 30 days")
}

// cleanupExpiredBills finds all bills soft-deleted more than 30 days ago,
// removes their attachment files from storage, then permanently deletes
// the bill and related records from the database.
func cleanupExpiredBills(db *gorm.DB, st *storage.Storage) {
	log.Printf("[cron] cleanup started")

	repo := bill.NewRepository(db)
	cutoff := time.Now().AddDate(0, 0, -30)

	bills, err := repo.FindExpiredBills(cutoff)
	if err != nil {
		log.Printf("[cron] failed to find expired bills: %v", err)
		return
	}

	if len(bills) == 0 {
		log.Printf("[cron] cleanup completed: no expired bills found")
		return
	}

	deleted := 0
	for _, b := range bills {
		// Delete attachment files from storage before removing DB records.
		var attachments []models.BillAttachment
		if err := db.Where("bill_id = ?", b.ID).Find(&attachments).Error; err != nil {
			log.Printf("[cron] failed to query attachments for bill %d: %v", b.ID, err)
			continue
		}

		for _, att := range attachments {
			if err := st.Delete(att.FileURL); err != nil {
				log.Printf("[cron] failed to delete file %s for bill %d: %v", att.FileURL, b.ID, err)
			}
		}

		// PermanentDelete removes Transfer + BillAttachment records and the Bill itself.
		if err := repo.PermanentDelete(b.ID); err != nil {
			log.Printf("[cron] failed to permanently delete bill %d: %v", b.ID, err)
			continue
		}

		log.Printf("[cron] permanently deleted bill %d", b.ID)
		deleted++
	}

	log.Printf("[cron] cleanup completed: %d bill(s) purged out of %d expired", deleted, len(bills))
}
