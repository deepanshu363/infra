import { help } from './Help';
import {
  SET_TYPE_DESCRIPTION,
  SET_TYPE_HOSTED_ON,
  SET_TYPE_NAME,
  SET_TYPE_SERVICE,
  SET_TYPE_FILE_DIFFERENCE,
} from '../../../../redux/slices/signing';
import { BoolControl } from '../../../Common/Form/BoolControl';
import { EditModalProps } from '../../../Modals/types';
import { NoPermission } from '../../../Auth/NoPermission';
import { ProxyForm } from '../../../Common/Form/ProxyForm';
import { SelectControl } from '../../../Common/Form/SelectControl';
import { ShowIf } from '../../../Utility/Show';
import { TextControl } from '../../../Common/Form/TextControl';
import { UPDATE_TYPE_API } from '../../../../redux/epics/signing/updateTypeEpic';

export const EditTypeForm = ({ operation }: EditModalProps) => (
  <div>
    <ShowIf value={operation === 'edit'}>
      <NoPermission item="this type" apis={[UPDATE_TYPE_API]} style={{ marginBottom: 15 }} />
    </ShowIf>
    <ProxyForm disabled={state => state.docker.managing}>
      <TextControl
        autoFocus
        name="Name"
        help={help.type.name}
        selector={state => state.signing.type.Name}
        set={SET_TYPE_NAME}
        required
      />
      <TextControl
        name="Description"
        help={help.type.description}
        selector={state => state.signing.type.Description}
        set={SET_TYPE_DESCRIPTION}
        required
      />
      <SelectControl
        name="Hosted on"
        help={help.type.hostedon}
        selector={state => state.signing.type.HostedOn}
        set={SET_TYPE_HOSTED_ON}
        groups={[{ selector: () => ['linux', 'osx', 'windows'] }]}
        label={p => p}
        value={p => p}
        required
      />
      <SelectControl
        name="Service"
        help={help.type.service}
        selector={state => String(state.signing.type.ServiceId || '')}
        set={SET_TYPE_SERVICE}
        groups={[
          {
            selector: state =>
              [...state.signing.data.Services].sort((a, b) => a.Name.localeCompare(b.Name)),
          },
        ]}
        label={s => s.Name}
        value={s => String(s.Id)}
        required
      />
      <BoolControl
        name="FileDifference"
        help={{ content: help.type.filedifference, style: { bottom: 20 } }}
        selector={state => state.signing.type.FileDifference}
        set={SET_TYPE_FILE_DIFFERENCE}
      />
    </ProxyForm>
  </div>
);
