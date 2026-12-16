import { ProxyForm } from '../../../Common/Form/ProxyForm';
import {
  SET_BUILD_CONFIGURATION_VALUE_DESCRIPTION,
  SET_BUILD_CONFIGURATION_VALUE_KEY,
  SET_BUILD_CONFIGURATION_VALUE_VALUE,
} from '../../../../redux/slices/configuration';
import { TextControl } from '../../../Common/Form/TextControl';

export const EditValueForm = () => (
  <ProxyForm disabled={state => state.buildConfiguration.managing}>
    <TextControl
      autoFocus
      name="Key"
      selector={state => state.buildConfiguration.value.NewKey ?? ''}
      set={SET_BUILD_CONFIGURATION_VALUE_KEY}
      maxLength={50}
      required
    />
    <TextControl
      name="Value"
      selector={state => state.buildConfiguration.value.Value}
      set={SET_BUILD_CONFIGURATION_VALUE_VALUE}
      maxLength={1000}
      rows={3}
      required
    />
    <TextControl
      name="Description"
      selector={state => state.buildConfiguration.value.Description}
      set={SET_BUILD_CONFIGURATION_VALUE_DESCRIPTION}
      maxLength={100}
      rows={3}
      required
    />
  </ProxyForm>
);
