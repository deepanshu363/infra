import { describe, it, expect, vi, MockedFunction } from 'vitest';
import { useBuildRouteParams, useProductRouteParams } from './useRouteParams';
import { useParams } from 'wouter';

vi.mock('wouter', () => ({
  useParams: vi.fn(),
}));

const useParamsMock = useParams as MockedFunction<typeof useParams>;

describe('useRouteParams hook', () => {
  it('should return empty product object', () => {
    useParamsMock.mockImplementationOnce(() => ({}));
    expect(useProductRouteParams()).toEqual({
      component: '',
      product: '',
      version: '',
    });
  });
  it('should return full product object', () => {
    useParamsMock.mockImplementationOnce(() => ({
      component: 'component',
      product: 'product',
      version: 'version',
    }));
    expect(useProductRouteParams()).toEqual({
      component: 'component',
      product: 'product',
      version: 'version',
    });
  });
  it('should return empty product object', () => {
    useParamsMock.mockImplementationOnce(() => ({}));
    expect(useBuildRouteParams()).toEqual({
      branch: '',
      build: '',
      component: '',
      product: '',
      version: '',
    });
  });
  it('should return full product object', () => {
    useParamsMock.mockImplementationOnce(() => ({
      branch: 'branch',
      build: 'build',
      component: 'component',
      product: 'product',
      version: 'version',
    }));
    expect(useBuildRouteParams()).toEqual({
      branch: 'branch',
      build: 'build',
      component: 'component',
      product: 'product',
      version: 'version',
    });
  });
});
