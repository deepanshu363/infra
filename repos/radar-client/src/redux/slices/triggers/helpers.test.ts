import { describe, expect, it } from 'vitest';
import { RootState } from '../../store';
import {
  isMultibranch,
  parseTriggerParameters,
  selectAvailableParameters,
  selectParameterChoices,
  sourceProductSelector,
  withAnyVersion,
} from './helpers';
import { mockTrigger } from './mocks';

describe('helpers', () => {
  describe('withAnyVersion', () => {
    it('asNull', () => {
      expect(withAnyVersion.asNull(mockTrigger)).toEqual(mockTrigger);
      expect(
        withAnyVersion.asNull({
          ...mockTrigger,
          SourceComponentId: -1,
        }),
      ).toEqual({
        ...mockTrigger,
        SourceComponentId: null,
      });
    });
    it('asNumber', () => {
      expect(withAnyVersion.asNumber(mockTrigger)).toEqual(mockTrigger);
      expect(
        withAnyVersion.asNumber({
          ...mockTrigger,
          SourceComponentId: null,
        } as any),
      ).toEqual({
        ...mockTrigger,
        SourceComponentId: -1,
      });
    });
  });

  it('isMultibranch', () => {
    const jobs = {
      jobs: {
        data: [{ Id: 123, Type: 'mb pipeline' }, { Id: 456, ScmProvider: 'github' }, { Id: 789 }],
      },
    };
    type Test = {
      id: number;
      result: boolean;
    };
    const tests: Test[] = [
      { id: 123, result: true },
      { id: 456, result: true },
      { id: 789, result: false },
      { id: 0, result: false },
    ];
    tests.forEach(test => {
      const state = {
        jobs,
        triggers: { trigger: { TargetJobId: test.id } },
      } as unknown as RootState;
      expect(isMultibranch(state)).toBe(test.result);
    });
  });

  it('sourceProductSelector', () => {
    const state = {
      launchpad: { products: [{ ProductID: 123 }, { ProductID: 456 }] },
      triggers: { trigger: { SourceProductId: 123 } },
    } as unknown as RootState;
    expect(sourceProductSelector(state)).toEqual({ ProductID: 123 });
  });

  it('selectAvailableParameters', () => {
    const state = {
      jobs: { parameters: { data: [{ name: 'abc' }, { name: 'xyz' }] } },
      triggers: { trigger: { Parameters: [{ Key: 'abc' }] } },
    } as unknown as RootState;
    expect(selectAvailableParameters(state)).toEqual([{ name: 'xyz' }]);
  });

  it('selectParameterChoices', () => {
    const state = {
      jobs: {
        parameters: {
          data: [
            { name: 'abc', type: 'ChoiceParameterDefinition', choices: ['x', 'a', 'x', 'b'] },
            { name: 'def', type: 'BooleanParameterDefinition' },
            { name: 'xyz' },
          ],
        },
      },
    } as unknown as RootState;
    expect(selectParameterChoices('abc')(state)).toEqual(['x', 'a', 'b']);
    expect(selectParameterChoices('def')(state)).toEqual(['true', 'false']);
    expect(selectParameterChoices('xyz')(state)).toEqual([]);
  });

  it('parseTriggerParameters', () => {
    const configs = ['Build Number', 'product name'];
    expect(parseTriggerParameters([], configs)).toEqual([]);
    expect(
      parseTriggerParameters(
        [
          { Key: 'DUMMY1', Value: '' },
          { Key: 'DUMMY2', Value: 'dummy' },
        ],
        configs,
      ),
    ).toEqual([
      { Key: 'DUMMY1', Value: [] },
      { Key: 'DUMMY2', Value: [{ type: 'literal', value: 'dummy' }] },
    ]);
    expect(
      parseTriggerParameters(
        [
          { Key: 'DUMMY1', Value: '%Build Number%' },
          { Key: 'DUMMY2', Value: 'foo%Build Number%bar' },
          { Key: 'DUMMY3', Value: '%%Build Number%Build Number%Build Number%%' },
        ],
        configs,
      ),
    ).toEqual([
      { Key: 'DUMMY1', Value: [{ type: 'configured', value: 'Build Number' }] },
      {
        Key: 'DUMMY2',
        Value: [
          { type: 'literal', value: 'foo' },
          { type: 'configured', value: 'Build Number' },
          { type: 'literal', value: 'bar' },
        ],
      },
      {
        Key: 'DUMMY3',
        Value: [
          { type: 'literal', value: '%' },
          { type: 'configured', value: 'Build Number' },
          { type: 'literal', value: 'Build Number' },
          { type: 'configured', value: 'Build Number' },
          { type: 'literal', value: '%' },
        ],
      },
    ]);
  });
});
