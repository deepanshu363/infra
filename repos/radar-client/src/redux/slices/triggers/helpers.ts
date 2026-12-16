import { KeyValuePair } from '../../../types/kvp';
import { ParsedTriggerParameter, Trigger } from './types';
import { RootState } from '../../store';
import uniq from 'lodash/uniq';

/**
 * In the backend the "ANY VERSION" is `null`, but here in the client
 * `null` means "no value has been selected". To work around this mismatch,
 * the `null` values coming from the backend are mapped to `-1` and then
 * again from `-1` back to `null` when they are submitted back to the backend.
 */
export const withAnyVersion = {
  /**
   * @param trigger The trigger to re-map before sending it to the backend
   * @returns The updated trigger
   */
  asNull: (trigger: Trigger) => ({
    ...trigger,
    SourceComponentId: Number(trigger.SourceComponentId) > 0 ? trigger.SourceComponentId : null,
  }),
  /**
   * @param trigger The trigger received from the backend to re-map
   * @returns The updated trigger
   */
  asNumber: (trigger: Trigger) => ({
    ...trigger,
    SourceComponentId: trigger.SourceComponentId ?? -1,
  }),
};

/**
 * Redux selector that returns `true` if a multibranch pipeline
 * is selected as the target job in the edit trigger form.
 *
 * @param state Redux state
 * @returns `true` or `false`
 */
export const isMultibranch = (state: RootState) => {
  const job = state.jobs.jobs.data.find(j => j.Id === state.triggers.trigger.TargetJobId);
  if (!job) {
    return false;
  }
  return job.Type === 'mb pipeline' || job.ScmProvider === 'github';
};

/**
 * Redux selector that returns the source product in the edit trigger form
 *
 * @param state Redux state
 * @returns The source product in the trigger form
 */
export const sourceProductSelector = (state: RootState) =>
  state.launchpad.products.find(p => p.ProductID === state.triggers.trigger.SourceProductId);

/**
 * Redux selector that returns all the unused parameters for a build system job
 * @param state Redux state
 * @returns A list of available parameter names
 */
export const selectAvailableParameters = (state: RootState) =>
  state.jobs.parameters.data.filter(
    param => state.triggers.trigger.Parameters.map(p => p.Key).indexOf(param.name) === -1,
  );

/**
 * Redux selector generator that, when passed to `useAppSelector`
 * will return all the available choices for a build system job parameter.
 *
 * @param name The name of the parameter for which to find the choices
 * @returns A redux selector
 */
export const selectParameterChoices = (name: string) => (state: RootState) => {
  const parameter = state.jobs.parameters.data.find(p => p.name === name);
  if (parameter && parameter.type === 'ChoiceParameterDefinition') {
    return uniq(parameter.choices);
  } else if (parameter && parameter.type === 'BooleanParameterDefinition') {
    return ['true', 'false'];
  } else {
    return [];
  }
};

/**
 * Parses the trigger parameters into highlightable parts
 *
 * This parser is ported from the `TriggerHelper` class in the `radar-backend`
 * The implementation is as close to that parser as possible to facilitate future updates.
 *
 * @param parameters The parameters to parse
 * @param configs The names of dynamic parameters
 * @returns The parsed parameters that will be used to highlight the dynamic parameters
 */
export const parseTriggerParameters = (parameters: KeyValuePair[], configs: string[]) =>
  parameters.map(parameter => ({
    Key: parameter.Key,
    Value: parseTriggerParameter(parameter.Value, configs),
  }));

/**
 * Parses a trigger parameter into highlightable parts
 *
 * @param parameter The parameter to parse
 * @param configs The names of dynamic parameters
 * @returns The parsed parameter that will be used to highlight the dynamic parameters
 */
const parseTriggerParameter = (parameter: string, configs: string[]): ParsedTriggerParameter[] => {
  const parsed: ParsedTriggerParameter[] = [];
  var current = '';
  for (let i = 0; i < parameter.length; i++) {
    var found = isMatch(parameter, i, configs);
    if (!found) {
      current += parameter[i];
    } else {
      if (current.length > 0) {
        parsed.push({
          type: 'literal',
          value: current,
        });
        current = '';
      }
      parsed.push({
        type: 'configured',
        value: found,
      });
      i += found.length + 1;
    }
  }
  if (current.length > 0) {
    parsed.push({
      type: 'literal',
      value: current,
    });
  }
  return parsed;
};

/**
 * Checks if the next part in a string matches a placeholder
 * for one of the dynamic parameters.
 *
 * @param parameter The parameter value to check
 * @param i The index at which to check
 * @param configs The names of dynamic parameters
 * @returns `true` or `false`
 */
const isMatch = (parameter: string, i: number, configs: string[]) => {
  for (let j = 0; j < configs.length; j++) {
    var config = configs[j];
    if (
      i + config.length + 2 <= parameter.length &&
      parameter.substring(i, i + config.length + 2) === `%${config}%`
    ) {
      return config;
    }
  }
  return undefined;
};
