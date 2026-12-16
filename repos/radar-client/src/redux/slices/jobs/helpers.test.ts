import { describe, expect, it } from 'vitest';
import { mocks } from './mocks';
import { getDefaultGithubInstanceId, mapJobToForm } from './helpers';

describe('launchpad helpers', () => {
  describe('mapJobToForm', () => {
    it('should create empty job', () => {
      expect(mapJobToForm(1)).toEqual(mocks.emptyJobForm);
    });
    it('should map existing job', () => {
      expect(mapJobToForm(1, mocks.job)).toEqual(mocks.jobForm);
    });
  });
  describe('getDefaultGithubInstanceId', () => {
    it('should return number', () => {
      expect(getDefaultGithubInstanceId([mocks.githubInstance])).toBe(1);
    });
    it('should return zero', () => {
      expect(getDefaultGithubInstanceId([])).toBe(0);
    });
  });
});
