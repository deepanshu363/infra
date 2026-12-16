import { describe, expect, it } from 'vitest';
import {
  getActiveProductId,
  getActiveComponentId,
  getComponents,
  getVersions,
  mapComponentToForm,
  mapProductToForm,
  mapVersionToForm,
  sortMilestones,
  sortProducts,
} from './helpers';
import { mocks } from './mocks';

describe('launchpad helpers', () => {
  describe('getActiveProductId', () => {
    it('should get id for active product', () => {
      expect(
        getActiveProductId({
          launchpad: {
            product: { id: '123' },
            products: [{ ProductID: 123, Active: true }],
          },
        } as any),
      ).toBe('123');
    });
    it('should not get id for inactive product', () => {
      expect(
        getActiveProductId({
          launchpad: {
            product: { id: '123' },
            products: [{ ProductID: 123, Active: false }],
          },
        } as any),
      ).toBe('');
    });
  });
  describe('getActiveComponentId', () => {
    it('should get id for active component', () => {
      expect(
        getActiveComponentId({
          launchpad: {
            component: { id: '123' },
            components: [{ Id: 123, Active: true }],
          },
        } as any),
      ).toBe('123');
    });
    it('should not get id for inactive component', () => {
      expect(
        getActiveComponentId({
          launchpad: {
            component: { id: '123' },
            components: [{ Id: 123, Active: false }],
          },
        } as any),
      ).toBe('');
    });
  });
  describe('mapProductToForm', () => {
    it('should create empty product', () => {
      expect(mapProductToForm()).toEqual(mocks.emptyProductForm);
    });
    it('should map existing product', () => {
      expect(mapProductToForm(mocks.product)).toEqual(mocks.productForm);
    });
  });
  describe('mapComponentToForm', () => {
    it('should create empty component', () => {
      expect(mapComponentToForm([mocks.milestone], 0)).toEqual({
        ...mocks.emptyComponentForm,
        productId: 0,
      });
    });
    it('should map existing component', () => {
      expect(mapComponentToForm([mocks.milestone], 1, mocks.component)).toEqual(
        mocks.componentForm,
      );
    });
  });
  describe('mapVersionToForm', () => {
    it('should create empty version', () => {
      expect(mapVersionToForm()).toEqual(mocks.emptyVersionForm);
    });
    it('should map existing version', () => {
      expect(mapVersionToForm(mocks.version)).toEqual(mocks.versionForm);
    });
  });
  describe('getComponents', () => {
    it('should return empty array', () => {
      expect(getComponents()).toEqual([]);
    });
    it('should return component array', () => {
      expect(
        getComponents({ ComponentConfigs: [{ LongName: 'ZZZ' }, { LongName: 'AAA' }] } as any),
      ).toEqual([{ LongName: 'AAA' }, { LongName: 'ZZZ' }]);
    });
  });
  describe('getVersions', () => {
    const config = {
      Components: [
        { ComponentConfigId: 1, ComponentVersion: 'ZZZ' },
        { ComponentConfigId: 1, ComponentVersion: 'AAA' },
        { ComponentConfigId: 2, ComponentVersion: 'ABC' },
      ],
    } as any;
    it('should return empty array', () => {
      expect(getVersions(undefined, { Id: 3 } as any)).toEqual([]);
      expect(getVersions(config)).toEqual([]);
      expect(getVersions(config, { Id: 3 } as any)).toEqual([]);
    });
    it('should return component array', () => {
      expect(getVersions(config, { Id: 1 } as any)).toEqual([
        { ComponentConfigId: 1, ComponentVersion: 'AAA' },
        { ComponentConfigId: 1, ComponentVersion: 'ZZZ' },
      ]);
    });
  });

  describe('sortProducts', () => {
    it('should return products in order of component version', () => {
      expect(
        sortProducts([
          {
            ProductLongName: 'ZZZ',
            Components: [
              { ComponentVersion: '1.0.0' },
              { ComponentVersion: '3.7.0' },
              { ComponentVersion: '2.5.0' },
            ],
          },
          {
            ProductLongName: 'AAA',
            Components: [
              { ComponentVersion: '1.0.0' },
              { ComponentVersion: '3.7.0' },
              { ComponentVersion: '2.5.0' },
            ],
          },
        ] as any),
      ).toEqual([
        {
          ProductLongName: 'AAA',
          Components: [
            { ComponentVersion: '3.7.0' },
            { ComponentVersion: '2.5.0' },
            { ComponentVersion: '1.0.0' },
          ],
        },
        {
          ProductLongName: 'ZZZ',
          Components: [
            { ComponentVersion: '3.7.0' },
            { ComponentVersion: '2.5.0' },
            { ComponentVersion: '1.0.0' },
          ],
        },
      ]);
    });
  });

  describe('sortMilestones', () => {
    it('should return milestones in order of promotion state', () => {
      expect(sortMilestones([{ PromotionState: 50 }, { PromotionState: 20 }] as any)).toEqual([
        { PromotionState: 20 },
        { PromotionState: 50 },
      ]);
    });
  });
});
