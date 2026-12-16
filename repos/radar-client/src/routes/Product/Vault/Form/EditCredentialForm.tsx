import capitalize from 'lodash/capitalize';
import lowerCase from 'lodash/lowerCase';
import { Access } from './Access';
import { help } from './Help';
import { ProxyForm } from '../../../Common/Form/ProxyForm';
import { SelectControl } from '../../../Common/Form/SelectControl';
import {
  SET_CREDENTIAL_DESCRIPTION,
  SET_CREDENTIAL_ID,
  SET_CREDENTIAL_SECRET,
  SET_CREDENTIAL_TYPE,
  SET_CREDENTIAL_USERNAME,
} from '../../../../redux/slices/vault';
import { ShowIf, ShowUnless } from '../../../Utility/Show';
import { TextControl } from '../../../Common/Form/TextControl';
import { WithDisabled } from '../../../Common/Form/WithDisabled';

export const EditCredentialForm = () => (
  <ProxyForm disabled={state => state.vault.managing}>
    <WithDisabled
      selector={state => !state.vault.credential.Custom || state.vault.credential.Available}
    >
      <SelectControl
        mode="Select"
        name="Type"
        set={SET_CREDENTIAL_TYPE}
        groups={[{ selector: () => ['usernamePassword', 'sshUserPrivateKey', 'string'] }]}
        selector={state => state.vault.credential.Type ?? ''}
        label={(type: string) => capitalize(lowerCase(type))}
        value={(type: string) => String(type)}
        help={help.type}
        required
      />
    </WithDisabled>
    <ShowIf value={state => Boolean(state.vault.credential.Type)}>
      <WithDisabled
        selector={state => state.vault.credential.Available || !state.vault.credential.Custom}
      >
        <TextControl
          name="Id"
          selector={state => state.vault.credential.Id}
          set={SET_CREDENTIAL_ID}
          help={help.id}
          regex={{
            pattern: '^[a-z0-9_]+$',
            title: 'The id must only contain lowercase alphanumeric characters and underscores',
          }}
        />
      </WithDisabled>
      <TextControl
        name="Description"
        selector={state => state.vault.credential.Description}
        set={SET_CREDENTIAL_DESCRIPTION}
        help={help.description}
        required={false}
      />
      <ShowUnless value={state => state.vault.credential.Type === 'string'}>
        <TextControl
          name="Username"
          selector={state => state.vault.credential.Username ?? ''}
          set={SET_CREDENTIAL_USERNAME}
          help={help.username}
        />
      </ShowUnless>
      <TextControl
        name="Secret"
        selector={state => state.vault.credential.Secret ?? ''}
        set={SET_CREDENTIAL_SECRET}
        rows={4}
        help={help.secret}
      />
      <Access />
    </ShowIf>
  </ProxyForm>
);
