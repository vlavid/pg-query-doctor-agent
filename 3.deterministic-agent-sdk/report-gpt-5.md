# Doctor Agents: Deterministic SQL Optimization (Copilot CLI)

## 1. Query

```sql
SELECT *
FROM orders
WHERE user_id = 123;
```

## 2. EXPLAIN ANALYZE

```
Seq Scan on orders  (cost=0.00..172.80 rows=44 width=32) (actual time=0.048..0.472 rows=11 loops=1)
  Filter: (user_id = 123)
  Rows Removed by Filter: 9989
Planning Time: 0.200 ms
Execution Time: 0.486 ms
```

## 3. Analysis
   - The query performs a Sequential Scan on orders and removes 9,989 rows to return 11 matches,
   indicating the table is at least ~10k rows and lacks a suitable index on user_id.
   - Seq Scan is inefficient for selective predicates like user_id = 123, especially as the table
   grows; it scans the entire table every time.
   - Estimated rows=44 vs actual rows=11 shows moderate selectivity; still good candidate for an
   index.
   - Planning and execution times are small now, but will scale poorly with table growth or higher
   concurrency.

   ## 4. Recommendations
   - Add a btree index on user_id to enable Index Scan, reducing I/O and CPU by reading only
   matching tuples.

   ```sql
   CREATE INDEX CONCURRENTLY IF NOT EXISTS orders_user_id_idx
   ON orders (user_id);
   ```

   Why this helps:
   - A btree index supports equality predicates efficiently (user_id = 123).
   - The planner can choose an Index Scan (or Index Only Scan if the query selects fewer columns
   and a covering index exists) to fetch only rows for user_id = 123 instead of scanning the entire
    table.
   - This reduces the number of pages read and rows tested, improving latency and throughput as
   orders grows.

   Optional (if patterns apply):
   - If you often filter by user_id and a secondary column (e.g., status or created_at), consider a
    composite index aligned to common WHERE clauses:

   ```sql
   -- Example if common query: WHERE user_id = ? AND status = ?
   CREATE INDEX CONCURRENTLY IF NOT EXISTS orders_user_id_status_idx
   ON orders (user_id, status);

   -- Example if common query: WHERE user_id = ? AND created_at >= ?
   CREATE INDEX CONCURRENTLY IF NOT EXISTS orders_user_id_created_at_idx
   ON orders (user_id, created_at);
   ```

   Note: Use CONCURRENTLY in production to avoid write locks; ensure you’re not inside a
   transaction block.
