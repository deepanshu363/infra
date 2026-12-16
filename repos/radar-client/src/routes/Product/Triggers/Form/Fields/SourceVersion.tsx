import { SelectControl } from '../../../../Common/Form/SelectControl';
import { SET_TRIGGER_SOURCE_VERSION } from '../../../../../redux/slices/triggers';
import { sourceProductSelector } from '../../../../../redux/slices/triggers/helpers';
import { stringSelector } from '../../../../../redux/helpers/selectors';
import { Version } from '../../../../../redux/slices/launchpad/types';

/**
 * Adds the default `any version` value to a list of versions.
 *
 * @param versions The list of versions to add to
 * @return The new list of versions
 */
const withDefault = (versions: Version[]) => [
  {
    Active: true,
    ComponentID: -1,
    ComponentConfigId: 0,
    ComponentLongName: '',
    ComponentName: '',
    ComponentVersion: 'ANY VERSION',
    NextBuildNumber: 0,
    ProductID: 0,
  },
  ...versions,
];

export const SourceVersion = () => (
  <SelectControl
    name="Source version"
    set={SET_TRIGGER_SOURCE_VERSION}
    groups={[
      {
        selector: state =>
          withDefault(
            sourceProductSelector(state)?.Components.filter(
              c => c.ComponentConfigId === state.triggers.trigger.SourceConfigId && c.Active,
            ) ?? [],
          ),
      },
    ]}
    selector={state => stringSelector(state.triggers.trigger.SourceComponentId)}
    label={(t: Version) => t.ComponentVersion}
    value={(t: Version) => String(t.ComponentID)}
    required
  />
);
