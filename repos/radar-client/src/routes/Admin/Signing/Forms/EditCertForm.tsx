import { help } from './Help';
import {
  SET_CERTIFICATE_DESCRIPTION,
  SET_CERTIFICATE_DESCRIPTION_URL,
  SET_CERTIFICATE_EXPIRATION_DATE,
  SET_CERTIFICATE_HASH,
  SET_CERTIFICATE_KEY_CONTAINER,
  SET_CERTIFICATE_NAME,
  SET_CERTIFICATE_PUBLIC_CERT,
  SET_CERTIFICATE_SELF_SIGNED,
} from '../../../../redux/slices/signing';
import { BoolControl } from '../../../Common/Form/BoolControl';
import { DateControl } from '../../../Common/Form/DateControl';
import { EditModalProps } from '../../../Modals/types';
import { NoPermission } from '../../../Auth/NoPermission';
import { ProxyForm } from '../../../Common/Form/ProxyForm';
import { ShowIf } from '../../../Utility/Show';
import { TextControl } from '../../../Common/Form/TextControl';
import { UPDATE_CERTIFICATE_API } from '../../../../redux/epics/signing/updateCertificateEpic';

export const EditCertForm = ({ operation }: EditModalProps) => (
  <div>
    <ShowIf value={operation === 'edit'}>
      <NoPermission
        item="this certificate"
        apis={[UPDATE_CERTIFICATE_API]}
        style={{ marginBottom: 15 }}
      />
    </ShowIf>
    <ProxyForm disabled={state => state.docker.managing}>
      <TextControl
        autoFocus
        name="Name"
        help={help.certificate.name}
        selector={state => state.signing.certificate.Name}
        set={SET_CERTIFICATE_NAME}
        required
      />
      <TextControl
        name="Description"
        help={help.certificate.description}
        selector={state => state.signing.certificate.Description}
        set={SET_CERTIFICATE_DESCRIPTION}
        required
      />
      <TextControl
        name="Hash"
        help={help.certificate.hash}
        selector={state => state.signing.certificate.Hash}
        set={SET_CERTIFICATE_HASH}
        required
      />
      <BoolControl
        name="Self signed"
        help={help.certificate.selfsigned}
        selector={state => state.signing.certificate.SelfSigned}
        set={SET_CERTIFICATE_SELF_SIGNED}
      />
      <TextControl
        name="Public cert"
        help={help.certificate.publiccert}
        selector={state => state.signing.certificate.PublicCert}
        set={SET_CERTIFICATE_PUBLIC_CERT}
        required
      />
      <TextControl
        name="Key container"
        help={help.certificate.keycontainer}
        selector={state => state.signing.certificate.KeyContainer}
        set={SET_CERTIFICATE_KEY_CONTAINER}
        required
      />
      <TextControl
        name="Description url"
        help={{ content: help.certificate.descriptionurl, style: { bottom: 20 } }}
        selector={state => state.signing.certificate.DescriptionUrl}
        set={SET_CERTIFICATE_DESCRIPTION_URL}
        required
      />
      <TextControl
        name="Expiration date"
        help={help.certificate.expirationdate}
        selector={state => state.signing.certificate.ExpirationDate}
        placeholder="YYYY-MM-DD"
        set={SET_CERTIFICATE_EXPIRATION_DATE}
        required
      />
      <DateControl
        dateFormat="yyyy-MM-dd"
        set={SET_CERTIFICATE_EXPIRATION_DATE}
        selector={state => state.signing.certificate.ExpirationDate}
      />
    </ProxyForm>
  </div>
);
