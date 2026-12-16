import {
  SET_BUILD_CONFIGURATION_GROUP_DESCRIPTION,
  SET_BUILD_CONFIGURATION_GROUP_NAME,
} from '../../../../redux/slices/configuration';
import { ProxyForm } from '../../../Common/Form/ProxyForm';
import { TextControl } from '../../../Common/Form/TextControl';

export const EditGroupForm = () => (
  <ProxyForm disabled={state => state.buildConfiguration.managing}>
    <TextControl
      autoFocus
      name="Name"
      selector={state => state.buildConfiguration.group.NewName ?? ''}
      set={SET_BUILD_CONFIGURATION_GROUP_NAME}
      maxLength={50}
      required
    />
    <TextControl
      name="Description"
      selector={state => state.buildConfiguration.group.Description}
      set={SET_BUILD_CONFIGURATION_GROUP_DESCRIPTION}
      maxLength={100}
      rows={3}
      required
    />
  </ProxyForm>
);
