import {
  InteropRecord,
  TestSummary,
  Promotion,
  TestRecord,
  TestSuite,
  TestCounts,
  MilestoneWithActions,
} from './types';

/**
 * Sorts a list of promotions in reverse chronological order
 *
 * @param promotions The list of promotions to sort
 * @returns The sorted list of promotions
 */
export const sortPromotions = (promotions: Promotion[]) => [
  ...promotions.sort((a, b) => b.BuildMilestonesRecordId - a.BuildMilestonesRecordId),
];

/**
 * Sorts a list of progressions in reverse promotion order
 *
 * @param progressions The list of progressions to sort
 * @returns The sorted list of progressions
 */
export const sortMilestones = (progressions: MilestoneWithActions[]) => [
  ...progressions.sort((a, b) => b.PromotionState - a.PromotionState),
];

/**
 * Adds the count of pending test cases to each interop test suite
 *
 * @param records The interop test records to process
 * @returns The updated interop test records
 */
export const addInteropSuiteCounts = (records: InteropRecord[]): InteropRecord[] =>
  records.map(record => ({
    ...record,
    Suites: record.Suites.map(suite => ({
      ...suite,
      Pending: suite.TotalTests - suite.Passed - suite.Failed,
    })),
  }));

/**
 * Generates a summary for all the interop test records
 *
 * @param records The interop test records to process
 * @returns The generated summary
 */
export const getInteropSummary = (records: InteropRecord[]): TestSummary[] => {
  let summary = {
    records: { TotalTests: 0, Passed: 0, Failed: 0, Pending: 0, Skipped: 0 },
    suites: { TotalTests: 0, Passed: 0, Failed: 0, Pending: 0, Skipped: 0 },
    cases: { TotalTests: 0, Passed: 0, Failed: 0, Pending: 0, Skipped: 0 },
  };
  for (let record of records) {
    summary.records.TotalTests++;
    if (record.Result.toUpperCase() === 'PASSED') {
      summary.records.Passed++;
    } else if (record.Result.toUpperCase() === 'FAILED') {
      summary.records.Failed++;
    } else {
      summary.records.Pending++;
    }
    for (let suite of record.Suites) {
      summary.suites.TotalTests++;
      if (suite.Result.toUpperCase() === 'PASSED') {
        summary.suites.Passed++;
      } else if (suite.Result.toUpperCase() === 'FAILED') {
        summary.suites.Failed++;
      } else {
        summary.suites.Pending++;
      }
      summary.cases.TotalTests += Number(suite.TotalTests);
      summary.cases.Passed += Number(suite.Passed);
      summary.cases.Failed += Number(suite.Failed);
    }
    summary.cases.Pending = summary.cases.TotalTests - summary.cases.Passed - summary.cases.Failed;
  }
  return [
    { Type: 'records', ...summary.records },
    { Type: 'suites', ...summary.suites },
    { Type: 'cases', ...summary.cases },
  ];
};

/**
 * Returns the result of a test suite based on its counts
 *
 * @param counts The counts to evaluate
 * @returns The result of the test suite
 */
const getTestSuiteResult = (counts: TestCounts) => {
  if (counts.Pending > 0) {
    return 'Pending';
  } else if (counts.Failed > 0) {
    return 'Failed';
  } else if (counts.TotalTests === 0) {
    return 'Passed';
  } else if (counts.Skipped === counts.TotalTests) {
    return 'Skipped';
  } else {
    return 'Passed';
  }
};

/**
 * Adds the count of pending test cases to each test suite
 *
 * @param records The test records to process
 * @returns The updated test records
 */
export const addTestSuiteCounts = (records: TestRecord[]): TestRecord[] =>
  records.map(record => ({
    ...record,
    TestSuites: record.TestSuites.map(suite => {
      const counts = getTestSuiteCounts(suite);
      return {
        ...suite,
        ...counts,
        Result: getTestSuiteResult(counts),
      };
    }),
  }));

/**
 * Retuns the counts for one test suite
 *
 * @param suite The test suite to get the counts for
 * @returns The counts for the test suite
 */
const getTestSuiteCounts = (suite: TestSuite): TestCounts =>
  suite.TestCaseResults.reduce(
    (prev, next) => {
      const result = String(next.Result).toLowerCase().trim();
      if (result.startsWith('fail')) {
        prev.Failed++;
      } else if (result.startsWith('pass')) {
        prev.Passed++;
      } else if (result.startsWith('skip')) {
        prev.Skipped++;
      }
      prev.Pending = prev.TotalTests - prev.Failed - prev.Passed - prev.Skipped;
      return prev;
    },
    {
      TotalTests: suite.TotalNumberOfTests,
      Passed: 0,
      Failed: 0,
      Skipped: 0,
      Pending: 0,
    },
  );

/**
 * Generates a summary for all the test records
 *
 * @param records The test records to process
 * @returns The generated summary
 */
export const getTestSummary = (records: TestRecord[]): TestSummary[] => {
  let summary = {
    records: { TotalTests: 0, Passed: 0, Failed: 0, Pending: 0, Skipped: 0 },
    suites: { TotalTests: 0, Passed: 0, Failed: 0, Pending: 0, Skipped: 0 },
    cases: { TotalTests: 0, Passed: 0, Failed: 0, Pending: 0, Skipped: 0 },
  };
  for (let record of records) {
    summary.records.TotalTests++;
    const result = String(record.Result).toUpperCase();
    if (result === 'PASSED') {
      summary.records.Passed++;
    } else if (result === 'FAILED') {
      summary.records.Failed++;
    } else {
      summary.records.Pending++;
    }
    for (let suite of record.TestSuites) {
      const counts = getTestSuiteCounts(suite);
      summary.suites.TotalTests++;
      const result = getTestSuiteResult(counts);
      summary.suites[result]++;
      summary.cases.TotalTests += counts.TotalTests;
      summary.cases.Failed += counts.Failed;
      summary.cases.Passed += counts.Passed;
      summary.cases.Skipped += counts.Skipped;
      summary.cases.Pending += counts.Pending;
    }
  }
  return [
    { Type: 'records', ...summary.records },
    { Type: 'suites', ...summary.suites },
    { Type: 'cases', ...summary.cases },
  ];
};
