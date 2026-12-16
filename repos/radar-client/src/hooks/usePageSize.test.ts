import { usePageSize } from './usePageSize';
import { useSelector } from 'react-redux';
import { describe, it, expect, vi, MockedFunction } from 'vitest';

vi.mock('react-redux', () => ({
  useSelector: vi.fn(),
}));

const mockUseSelector = useSelector as MockedFunction<typeof useSelector>;

describe('usePageSize', () => {
  it('should return 47', () => {
    mockUseSelector.mockImplementationOnce(selector =>
      selector({
        common: { banner: { open: false } },
      }),
    );
    expect(usePageSize()).toEqual({
      height: 'calc(100vh - 47px)',
      top: 47,
    });
  });
});
