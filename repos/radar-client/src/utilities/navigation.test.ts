import { makePath, makeProductPath, makeComponentPath } from './navigation';
import { describe, expect, it } from 'vitest';

describe('makePath', () => {
  it('should make path', () => {
    expect(
      makePath({
        product: 'PROD',
        component: '',
      }),
    ).toBe('/Product/PROD');
  });
  it('should make path with component', () => {
    expect(
      makePath({
        product: 'PROD',
        component: 'COMP',
      }),
    ).toBe('/Product/PROD/Builds/COMP');
  });
  it('should make path with component version', () => {
    expect(
      makePath({
        product: 'PROD',
        component: 'COMP',
        version: '1 0',
      }),
    ).toBe('/Product/PROD/Builds/COMP/1%200');
  });
});

describe('makeProductPath', () => {
  it('should not make path', () => {
    expect(
      makeProductPath({
        product: 'PROD',
        component: '',
      }),
    ).not.toBeDefined();
  });
  it('should make path', () => {
    expect(
      makeProductPath({
        product: 'PROD',
        component: 'COMP',
      }),
    ).toBe('/Product/PROD');
  });
});

describe('makeComponentPath', () => {
  it('should not make path', () => {
    expect(
      makeComponentPath({
        product: 'PROD',
        component: '',
      }),
    ).not.toBeDefined();
    expect(
      makeComponentPath({
        product: 'PROD',
        component: 'COMP',
      }),
    ).not.toBeDefined();
  });
  it('should make path', () => {
    expect(
      makeComponentPath({
        product: 'PROD',
        component: 'COMP',
        version: '1.0',
      }),
    ).toBe('/Product/PROD/Builds/COMP');
  });
});
