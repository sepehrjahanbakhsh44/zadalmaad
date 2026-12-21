# Kihaan initial corpus — editorial review log

Date: 2026-12-21
Dataset: `backend/seeds/kihaan-initial-100-review.json`

## Scope and outcome

- Reviewed all 100 candidate entries for wording, directness of the cited Quranic passage, and risk of presenting a disputed fiqh conclusion as universal.
- This is a preliminary editorial/source-alignment pass, not a religious ruling, scholarly tafsir review, or substitute for approval by a qualified reviewer.
- All entries remain `awaiting_human_review`. None is approved for publication or loaded into the published D1 knowledge table.

## Corrections made in this pass

| Item | Editorial change |
|---:|---|
| 1 | Narrowed the definition to what the cited verse supports: Quran as guidance for the God-conscious. |
| 10 | Clarified the distinction between Arabic text and translation, and noted variation among translations. |
| 22 | Clarified that believers affirm all messengers while Quran 2:253 also mentions differing ranks. |
| 28 | Replaced the weak reference to 19:1 with the Mary narrative at 19:16–34. |
| 33 | Avoided implying that two cited verses alone provide a complete prayer timetable; noted the need for Sunnah and fiqh sources. |
| 39 | Clarified that Quran 40:60 connects supplication with worship, rather than reducing it to one particular prayer. |
| 45 | Added that illness/travel thresholds and make-up details require school-/marja-aware fiqh review. |
| 52 | Separated the Quranic obligation of zakat from technical fiqh rules such as thresholds and eligible assets. |
| 75 | Added a caution that the scope and implications of Quran 2:256 are discussed in tafsir and legal scholarship. |
| 77 | Restored the immediate context of Quran 5:32 (the Children of Israel) and avoided overclaiming a direct legal ruling. |
| 93 | Tightened the wording to match the cited descriptions of those whom God loves. |
| 98 | Clarified that Quran 66:6 is an exhortation to protect oneself and one's family, alongside broader afterlife warnings. |

## Publication blockers

1. A qualified Quran/tafsir reviewer must verify every answer against a named translation and, where needed, a recognized tafsir.
2. Fiqh-sensitive items must either identify the school/marja and cite its authoritative source, or remain general and explicitly non-fatwa.
3. Source links must be checked by the reviewer and a stable edition/translation should be selected for citations.
4. Reviewer identity and review timestamp must be recorded before any item is imported into `kihaan_knowledge`.
5. Only approved items may be published. Never infer approval from this preliminary editorial pass.

## Important implementation note

The seed JSON is a review artifact only. The Worker does not read it as published knowledge, and no production binding, migration, or deployment was changed as part of this review.
