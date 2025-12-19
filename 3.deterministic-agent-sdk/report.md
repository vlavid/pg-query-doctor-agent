# Doctor Agents: Deterministic SQL Optimization (Copilot CLI)

## 1. Query

```sql
SELECT *
FROM orders
WHERE user_id = 123;
```

## 2. EXPLAIN ANALYZE

```
Seq Scan on orders  (cost=0.00..172.80 rows=44 width=32) (actual time=0.071..0.451 rows=7 loops=1)
  Filter: (user_id = 123)
  Rows Removed by Filter: 9993
Planning Time: 0.166 ms
Execution Time: 0.464 ms
```

## 3. Analysis
   - The query performs a Sequential Scan on orders, filtering by user_id = 123.
   - Rows Removed by Filter: 9993 indicates scanning ~10k rows to return 7 rows — inefficient for
   larger tables.
   - The planner estimated 44 rows but found 7, suggesting stats may be slightly off, but the main
   issue is the lack of an index on user_id.

   ## 4. Recommendations
   - Create a btree index on user_id to enable an Index Scan (or Index-Only Scan if the query can
   be covered).

   ```sql
   -- Safest in production to avoid long table locks:
   CREATE INDEX CONCURRENTLY idx_orders_user_id ON orders (user_id);
   ```

   Why this helps:
   - With the index, PostgreSQL can directly locate rows for user_id = 123 instead of scanning the
   entire table, reducing I/O and CPU.
   - For selective predicates (returning few rows), an index changes the plan from Seq Scan to
   Index Scan, making execution time scale with matching rows rather than table size.
   - If the query often selects only a subset of columns and those are included in the index (not
   needed here due to SELECT *), PostgreSQL could use an Index-Only Scan if visibility map permits,
    further reducing heap access.

   Optional (only if you frequently filter additionally by status or created_at):
   ```sql
   -- Use if common pattern is WHERE user_id = ? AND status = ?
   CREATE INDEX CONCURRENTLY idx_orders_user_id_status ON orders (user_id, status);

   -- Or for time-range queries per user:
   CREATE INDEX CONCURRENTLY idx_orders_user_id_created_at ON orders (user_id, created_at);
   ```

   Maintenance tip:
   ```sql
   -- Refresh statistics if estimates are off:
   ANALYZE orders;
   ```
