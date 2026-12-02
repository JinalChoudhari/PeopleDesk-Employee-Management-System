# Backup and restore

Back up before every upgrade (especially before adding a new `V2__...` migration):

```bash
mysqldump -u root -p --single-transaction --routines peopledesk > peopledesk_backup_$(date +%F).sql
```

Test a new migration on a copy first:

```bash
mysql -u root -p -e "CREATE DATABASE peopledesk_test CHARACTER SET utf8mb4"
mysql -u root -p peopledesk_test < peopledesk_backup_YYYY-MM-DD.sql
# start the app with DB_NAME=peopledesk_test and check it starts cleanly
```

Restore:

```bash
mysql -u root -p -e "DROP DATABASE IF EXISTS peopledesk; CREATE DATABASE peopledesk CHARACTER SET utf8mb4"
mysql -u root -p peopledesk < peopledesk_backup_YYYY-MM-DD.sql
```

Profile photos are files, not database rows: also back up the folder set in `UPLOAD_DIR` (default `./uploads`).
