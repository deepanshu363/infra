import { describe, expect, it } from 'vitest';
import {
  addInteropSuiteCounts,
  addTestSuiteCounts,
  getInteropSummary,
  getTestSummary,
  sortMilestones,
  sortPromotions,
} from './helpers';
import {
  mock_interop_records,
  mock_interop_summary,
  mock_test_records,
  mock_test_summary,
} from '../../../test/mocks/build';
import { InteropRecord, TestRecord } from './types';

describe('build slice helpers', () => {
  it('sortPromotions', () => {
    const promotions = [
      {
        Actions: [],
        BuildMilestonesRecordId: 3,
        BuildRecordId: 4,
        Comment: '',
        NewBuildMilestone: '',
        PreviousBuildMilestone: '',
        Timestamp: '',
        Username: '',
      },
      {
        Actions: [],
        BuildMilestonesRecordId: 1,
        BuildRecordId: 4,
        Comment: '',
        NewBuildMilestone: '',
        PreviousBuildMilestone: '',
        Timestamp: '',
        Username: '',
      },
      {
        Actions: [],
        BuildMilestonesRecordId: 2,
        BuildRecordId: 4,
        Comment: '',
        NewBuildMilestone: '',
        PreviousBuildMilestone: '',
        Timestamp: '',
        Username: '',
      },
    ];
    expect(sortPromotions(promotions).map(p => p.BuildMilestonesRecordId)).toEqual([3, 2, 1]);
  });
  it('sortMilestones', () => {
    const milestones = [
      {
        BuildMileStoneId: 1,
        BuildMilestoneName: '',
        BuildMileStoneLevel: 1,
        PromotionState: 1,
        Actions: [],
      },
      {
        BuildMileStoneId: 1,
        BuildMilestoneName: '',
        BuildMileStoneLevel: 1,
        PromotionState: 3,
        Actions: [],
      },
      {
        BuildMileStoneId: 1,
        BuildMilestoneName: '',
        BuildMileStoneLevel: 1,
        PromotionState: 2,
        Actions: [],
      },
    ];
    expect(sortMilestones(milestones).map(m => m.PromotionState)).toEqual([3, 2, 1]);
  });

  it('addInteropSuiteCounts', () => {
    const actual = addInteropSuiteCounts(mock_interop_records);
    const expected: InteropRecord[] = [
      {
        Architecture: 'test architecture 1',
        Id: 1,
        Platform: 'test platform 1',
        Result: 'Failed',
        Suites: [
          {
            Id: 456,
            Name: 'test suite 1',
            Result: 'Passed',
            Passed: 1,
            Pending: 98,
            Failed: 1,
            Skipped: 0,
            TotalTests: 100,
          },
          {
            Id: 789,
            Name: 'test suite 2',
            Result: 'Failed',
            Passed: 10,
            Pending: 0,
            Failed: 10,
            Skipped: 0,
            TotalTests: 20,
          },
        ],
        Type: 'test type 1',
        URL: 'http://interop.example.com/1/',
      },
      {
        Architecture: 'test architecture 1',
        Id: 2,
        Platform: 'test platform 1',
        Result: 'Passed',
        Suites: [],
        Type: 'test type 2',
        URL: 'http://interop.example.com/2/',
      },
      {
        Architecture: 'test architecture 1',
        Id: 3,
        Platform: 'test platform 1',
        Result: 'Unknown',
        Suites: [
          {
            Failed: 10,
            Id: 789,
            Name: 'DUMMY',
            Passed: 10,
            Pending: 0,
            Result: '',
            Skipped: 0,
            TotalTests: 20,
          },
        ],
        Type: 'test type 3',
        URL: 'http://interop.example.com/3/',
      },
    ];
    expect(actual).toEqual(expected);
  });

  it('getInteropSummary', () => {
    expect(getInteropSummary(mock_interop_records)).toEqual(mock_interop_summary);
  });

  it('addTestSuiteCounts', () => {
    const actual = addTestSuiteCounts(mock_test_records);
    const expected: TestRecord[] = [
      {
        Architecture: 'test architecture 1',
        BuildRecordId: 1,
        Platform: 'test platform 1',
        Result: 'Failed',
        TestRecordId: 1,
        TestSuites: [
          {
            Failed: 1,
            Passed: 1,
            Pending: 0,
            Result: 'Failed',
            Skipped: 1,
            TotalNumberOfTests: 3,
            TestCaseResults: [
              {
                Name: 'test case name 1',
                Result: 'Pass',
                TestResultId: 0,
              },
              {
                Name: 'test case name 2',
                Result: 'Skip',
                TestResultId: 0,
              },
              {
                Name: 'test case name 3',
                Result: 'Fail',
                TestResultId: 0,
              },
            ],
            TestRecordId: 1,
            TestSuiteId: 0,
            TestSuiteName: 'test suite name 1',
            TotalTests: 3,
          },
          {
            Failed: 0,
            Passed: 0,
            Pending: 0,
            Result: 'Skipped',
            Skipped: 2,
            TotalNumberOfTests: 2,
            TestCaseResults: [
              {
                Name: 'test case name 4',
                Result: 'Skip',
                TestResultId: 0,
              },
              {
                Name: 'test case name 5',
                Result: 'Skip',
                TestResultId: 0,
              },
            ],
            TestRecordId: 1,
            TestSuiteId: 0,
            TestSuiteName: 'test suite name 2',
            TotalTests: 2,
          },
          {
            Failed: 0,
            Passed: 1,
            Pending: 1,
            Result: 'Pending',
            Skipped: 0,
            TotalNumberOfTests: 2,
            TestCaseResults: [
              {
                Name: 'test case name 6',
                Result: 'Pending',
                TestResultId: 0,
              },
              {
                Name: 'test case name 7',
                Result: 'Pass',
                TestResultId: 0,
              },
            ],
            TestRecordId: 1,
            TestSuiteId: 0,
            TestSuiteName: 'test suite name 3',
            TotalTests: 2,
          },
          {
            Failed: 0,
            Passed: 0,
            Pending: 0,
            Result: 'Passed',
            Skipped: 0,
            TestCaseResults: [],
            TestRecordId: 1,
            TestSuiteId: 0,
            TestSuiteName: 'test suite name 4',
            TotalTests: 0,
            TotalNumberOfTests: 0,
          },
        ],
        TestType: 'test type 1',
        URL: 'http://test.example.com/1/',
      },
      {
        Architecture: 'test architecture 1',
        BuildRecordId: 1,
        Platform: 'test platform 1',
        Result: 'Passed',
        TestRecordId: 1,
        TestSuites: [],
        TestType: 'test type 2',
        URL: 'http://test.example.com/2/',
      },
      {
        Architecture: 'test architecture 1',
        BuildRecordId: 1,
        Platform: 'test platform 1',
        Result: 'Unknown',
        TestRecordId: 1,
        TestSuites: [],
        TestType: 'test type 3',
        URL: 'http://test.example.com/3/',
      },
    ];
    expect(actual).toEqual(expected);
  });

  it('getTestSummary', () => {
    expect(getTestSummary(mock_test_records)).toEqual(mock_test_summary);
  });
});
