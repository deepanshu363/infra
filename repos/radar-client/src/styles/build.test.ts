import { describe, expect, it } from 'vitest';
import { valueClassName } from './build';

const values: [string, string][] = [
  // Invalid values
  [undefined as unknown as string, 'text-body'],
  [null as unknown as string, 'text-body'],
  ['', 'text-body'],
  ['  ', 'text-body'],
  ['INVALID', 'text-body'],
  // Test results
  ['PENDING', 'text-warning'],
  // Build results
  // Taken from the production database
  ['ABORTED', 'text-body'],
  ['FAILED', 'text-danger'],
  ['IN_PROGRESS', 'text-warning'],
  ['NOT_EXECUTED', 'text-body'],
  ['NULL', 'text-body'],
  ['SUCCESS', 'text-success'],
  ['UNSTABLE', 'text-body'],
  // Literally all the possible milestones. Taken from:
  // https://enterprisetools.atlassian.net/wiki/x/YQBFJw
  ['BUILD IS A THROW-AWAY', 'text-body'],
  ['QUEUED', 'text-body'],
  ['BUILD STARTED', 'text-body'],
  ['BUILD FAILED', 'text-danger'],
  ['BUILD PASSED', 'text-success'],
  ['AUTOMATED UNIT TESTING IN-PROGRESS', 'text-warning'],
  ['AUTOMATED UNIT TESTING FAILED', 'text-danger'],
  ['AUTOMATED UNIT TESTING PASSED', 'text-success'],
  ['SMOKE-TEST FAILED', 'text-danger'],
  ['SMOKE-TEST: IN-PROGRESS', 'text-warning'],
  ['FUNCTIONAL VERIFICATION TEST IN-PROGRESS', 'text-warning'],
  ['FUNCTIONAL VERIFICATION TEST FAILED', 'text-danger'],
  ['FUNCTIONAL VERIFICATION TEST PASSED', 'text-success'],
  ['SMOKE-TEST PASSED', 'text-success'],
  ['Automated BVT IN-PROGRESS', 'text-warning'],
  ['Automated BVT FAILED', 'text-danger'],
  ['Automated BVT PASSED', 'text-success'],
  ['INSTALL VALIDATION IN-PROGRESS', 'text-warning'],
  ['INSTALL VALIDATION FAILED', 'text-danger'],
  ['INSTALL VALIDATION PASSED', 'text-success'],
  ['RELEASED TO QA (RTQA)', 'text-primary'],
  ['BUILD IS OBSOLETE', 'text-body'],
  ['BVT IN-PROGRESS', 'text-warning'],
  ['BVT FAILED', 'text-danger'],
  ['BVT PASSED', 'text-success'],
  ['PPCT Ready (including WHQL Signed)', 'text-body'],
  ['PPCT Failed', 'text-danger'],
  ['PPCT Passed', 'text-success'],
  ['RC', 'text-primary'],
  ['RELEASED TO SUPPORT (RTS)', 'text-primary'],
  ['RELEASED TO POINT-PRODUCTS (RTP)', 'text-primary'],
  ['RELEASED TO WEB (RTW)', 'text-primary'],
  ['RELEASED TO MANUFACTURING (RTM)', 'text-primary'],
];

describe('valueStyle', () => {
  values.forEach(test => {
    it(`should color ${test[0]} as ${test[1]}`, () => {
      expect(valueClassName(test[0])).toBe(test[1]);
    });
  });
});
