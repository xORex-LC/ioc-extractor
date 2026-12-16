# Checking retry budgets and JDBC binding

[Русская версия](../../ru/secure-coding/guidance/examples.md) · [Edition 1](../../../conventions/secure-coding-convention.md) · [Current obligations](../adoption.md#scope)

These examples illustrate how to distinguish outcomes. The numbers and API choices are illustrative. No test run or deployment result is reported here.

<a id="k04-2"></a>
## К04.2 · What survives a retry?

[Rule](../../../conventions/secure-coding-convention.md#k04-2) · [Card](../rules/input.md#k04-2) · [SD-SMB-01.1, revision 3](../../requirements/SD-SMB-01.md#requirements)

Suppose a document fetch allows 8 bytes across all attempts. The connection breaks after 5 bytes have been consumed. Start each trial from that same point with a fresh destination for the retry. Observe the actual bytes offered to the writer before cleanup.

| Next chunk | Counter reset on each attempt | Consumption carried forward |
|---|---|---|
| 3 bytes | Writes 3 | Writes 3. Total consumption reaches 8 |
| 4 bytes | Writes 4. The operation has consumed 9 | Rejects the entire chunk. Writes 0 on this retry |

The first trial alone would miss the error. The second distinguishes a fresh allowance from a shared budget. **К04.2** governs cumulative consumption. [К04.1](../../../conventions/secure-coding-convention.md#k04-1) and the whole-object contract govern refusal before writing any part of the oversized chunk. Meeting the byte limit alone cannot establish that the final file matches the listed length or may be published.

One implementation passes the same budget object to each attempt. A separate owner can also maintain the cumulative count. A test that calls one counter twice only checks that component. To check the chain, follow the retry coordinator through the transport and observe the final effect, including cleanup. Verify target-specific behavior separately. The document fetch obligation already applies. Extending it to other operations requires their own basis or activation.

<a id="k03-2"></a>
## К03.2 · Which part of a JDBC statement can vary?

[Rule](../../../conventions/secure-coding-convention.md#k03-2) · [Card](../rules/input.md#k03-2) · [SEC-INP-3](../../../SECURITY-ENGINEERING.md) · [JDBC parameters](https://docs.oracle.com/en/java/javase/21/docs/api/java.sql/java/sql/PreparedStatement.html)

Use a synthetic table with two rows. Keep the text of `SELECT label FROM sample WHERE source_id = ? AND item_id = ?` fixed. Bind `O'Brien` and `west` as separate values. Give the second row the reversed pair and a different label.

- Check the statement and parameter values at the driver boundary. The first row alone should match. Reversing the parameters now changes the observable result. A successful lookup alone cannot show whether the values were bound or inserted into SQL text.
- For a write, bind the new label and the two identifiers as data. Read both rows back independently. Verify that only the intended label changed. A named parameter adapter and a positional prepared statement can both implement binding.
- A variable table name changes SQL structure. Evaluate it under [К03.3](../../../conventions/secure-coding-convention.md#k03-3) against the identifiers authorized for the operation and the dialect. Binding values cannot validate an identifier or establish atomicity.

SEC-INP-3 already covers the durable write path within its scope. The edition extends the binding rule to parameter positions on reads. Check any other independently applicable obligations before deciding on a particular query.
