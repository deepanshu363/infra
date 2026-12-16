import {
  SET_CONFIG_CERTIFICATE,
  SET_CONFIG_CUSTOM_CERT,
  SET_CONFIG_NAME,
  SET_CONFIG_TYPE,
} from '../../../../redux/slices/signing';
import { EditModalProps } from '../../../Modals/types';
import { help } from './Help';
import { isExpirationDateValid } from '../ExpirationDate';
import { NoPermission } from '../../../Auth/NoPermission';
import { ProxyForm } from '../../../Common/Form/ProxyForm';
import { SelectControl } from '../../../Common/Form/SelectControl';
import { ShowIf } from '../../../Utility/Show';
import { SigningCertificate } from '../../../../redux/slices/signing/types';
import { TextControl } from '../../../Common/Form/TextControl';
import { UPDATE_CONFIG_API } from '../../../../redux/epics/signing/updateConfigEpic';

export const EditConfigForm = ({ operation }: EditModalProps) => (
  <div>
    <ShowIf value={operation === 'edit'}>
      <NoPermission item="this config" apis={[UPDATE_CONFIG_API]} style={{ marginBottom: 15 }} />
    </ShowIf>
    <ProxyForm disabled={state => state.docker.managing}>
      <TextControl
        autoFocus
        name="Name"
        help={help.config.name}
        selector={state => state.signing.config.Name}
        set={SET_CONFIG_NAME}
        required
      />
      <SelectControl
        name="Type"
        help={help.config.type}
        selector={state => String(state.signing.config.TypeId || '')}
        set={SET_CONFIG_TYPE}
        groups={[
          {
            selector: state =>
              [...state.signing.data.Types].sort((a, b) => a.Name.localeCompare(b.Name)),
          },
        ]}
        label={t => t.Name}
        value={t => String(t.Id)}
        required
      />
      <TextControl
        name="Custom cert"
        help={help.config.customcert}
        selector={state => state.signing.config.CustomCert}
        set={SET_CONFIG_CUSTOM_CERT}
        required={false}
      />
      <SelectControl
        name="Certificate"
        help={{ content: help.config.certificate, style: { top: undefined, bottom: 35 } }}
        selector={state => String(state.signing.config.CertificateId || '')}
        disabled={(certificate: SigningCertificate) =>
          !isExpirationDateValid(certificate.ExpirationDate)
        }
        set={SET_CONFIG_CERTIFICATE}
        groups={[
          {
            selector: state =>
              [...state.signing.data.Certificates].sort((a, b) => a.Name.localeCompare(b.Name)),
          },
        ]}
        label={c => c.Name}
        value={c => String(c.Id)}
        required
      />
    </ProxyForm>
  </div>
);
