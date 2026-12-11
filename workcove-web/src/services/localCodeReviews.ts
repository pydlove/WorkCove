import {
  readUserScopedValue,
  writeUserScopedValue,
} from '@/services/userScopedStorage'
import type { CodeReviewRecord } from '@/types/codeReview'
import { sanitizeLegacyCodeReviewRecord } from '@/utils/codeReview'

const STORAGE_KEY = 'workcove.code-reviews.v1'
const MAX_RECORDS = 300

export function loadLocalCodeReviews(email: string) {
  const records = readUserScopedValue<CodeReviewRecord[]>(
    STORAGE_KEY,
    email,
  )
  return Array.isArray(records)
    ? records
        .filter(
          (record) =>
            record &&
            typeof record.id === 'string' &&
            typeof record.repositoryPath === 'string' &&
            typeof record.branch === 'string' &&
            Array.isArray(record.findings),
        )
        .map((record) => {
          const normalizedRecord =
            sanitizeLegacyCodeReviewRecord(record)
          return {
            ...normalizedRecord,
            reviewSince:
              typeof normalizedRecord.reviewSince === 'string'
                ? normalizedRecord.reviewSince
                : '',
            reviewUntil:
              typeof normalizedRecord.reviewUntil === 'string'
                ? normalizedRecord.reviewUntil
                : '',
            changedFiles: Array.isArray(
              normalizedRecord.changedFiles,
            )
              ? normalizedRecord.changedFiles
                  .filter(
                    (file): file is string =>
                      typeof file === 'string',
                  )
                  .map((file) => file.trim())
                  .filter(Boolean)
              : [],
            origin:
              normalizedRecord.origin === 'zentao-plan'
                ? ('zentao-plan' as const)
                : ('manual' as const),
            zentaoBugId:
              typeof normalizedRecord.zentaoBugId === 'number'
                ? normalizedRecord.zentaoBugId
                : null,
            zentaoBugRemoteId:
              typeof normalizedRecord.zentaoBugRemoteId ===
              'string'
                ? normalizedRecord.zentaoBugRemoteId
                : '',
          }
        })
        .slice(0, MAX_RECORDS)
    : []
}

export function saveLocalCodeReviews(
  email: string,
  records: CodeReviewRecord[],
) {
  writeUserScopedValue(
    STORAGE_KEY,
    email,
    records.slice(0, MAX_RECORDS),
  )
}
