import { BoolControl } from '../../../Common/Form/BoolControl';
import {
  SET_SERVICE_CLOUD,
  SET_SERVICE_DESCRIPTION,
  SET_SERVICE_NAME,
  SET_SERVICE_URL,
} from '../../../../redux/slices/signing';
import { EditModalProps } from '../../../Modals/types';
import { help } from './Help';
import { NoPermission } from '../../../Auth/NoPermission';
import { ProxyForm } from '../../../Common/Form/ProxyForm';
import { ShowIf } from '../../../Utility/Show';
import { TextControl } from '../../../Common/Form/TextControl';
import { UPDATE_SERVICE_API } from '../../../../redux/epics/signing/updateServiceEpic';

export const EditServiceForm = ({ operation }: EditModalProps) => (
  <div>
    <ShowIf value={operation === 'edit'}>
      <NoPermission item="this service" apis={[UPDATE_SERVICE_API]} style={{ marginBottom: 15 }} />
    </ShowIf>
    <ProxyForm disabled={state => state.docker.managing}>
      <TextControl
        autoFocus
        name="Name"
        help={help.service.name}
        selector={state => state.signing.service.Name}
        set={SET_SERVICE_NAME}
        required
      />
      <TextControl
        name="Description"
        help={help.service.description}
        selector={state => state.signing.service.Description}
        set={SET_SERVICE_DESCRIPTION}
        required
      />
      <TextControl
        name="Url"
        help={{ content: help.service.url, style: { bottom: 20 } }}
        selector={state => state.signing.service.Url}
        set={SET_SERVICE_URL}
        required
      />
      <BoolControl
        name="Is cloud"
        help={{ content: help.service.cloud, style: { bottom: 20 } }}
        selector={state => state.signing.service.IsCloud}
        set={SET_SERVICE_CLOUD}
      />
    </ProxyForm>
  </div>
);
