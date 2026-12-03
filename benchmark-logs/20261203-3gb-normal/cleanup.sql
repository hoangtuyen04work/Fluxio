BEGIN;
SELECT owner_id,active_bytes,reserved_bytes FROM account_storage_usage WHERE owner_id='fluxio' FOR UPDATE;
WITH removed AS (
 UPDATE stored_file SET state='DELETED',deleted_at=now()
 WHERE owner_id='fluxio' AND state='ACTIVE' AND id IN ('98bcdd2c-8232-4c82-ad89-bc086541f362','ea85d4c3-78ec-4791-8616-68f757e24262')
 RETURNING size_bytes
)
UPDATE account_storage_usage SET active_bytes=active_bytes-(SELECT coalesce(sum(size_bytes),0) FROM removed),version=version+1,updated_at=now() WHERE owner_id='fluxio';
SELECT owner_id,active_bytes,reserved_bytes,(SELECT sum(size_bytes) FROM stored_file WHERE owner_id='fluxio' AND state='ACTIVE') AS catalog_bytes FROM account_storage_usage WHERE owner_id='fluxio';
COMMIT;
