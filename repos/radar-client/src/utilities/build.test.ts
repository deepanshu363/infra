import { describe, expect, it } from 'vitest';
import { createBuildUrl } from './build';

describe('createBuildUrl()', () => {
  it('should create build( url', () => {
    expect(createBuildUrl('test component', 'test version', 'test branch', 'test build')).toBe(
      '/test%20component/test%20version/test%20branch/test%20build',
    );
  });
});
