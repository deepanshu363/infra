import { Actions } from './Actions';
import { Create } from './Create';
import { CREATE_CERTIFICATE_API } from '../../../redux/epics/signing/createCertificateEpic';
import { Delete } from './Delete';
import {
  DELETE_CERTIFICATE,
  FETCH_SIGNING_DATA,
  SHOW_EDIT_SIGNING_CERT_MODAL,
} from '../../../redux/slices/signing';
import { DELETE_CERTIFICATE_API } from '../../../redux/epics/signing/deleteCertificateEpic';
import { EditCertModal } from './Modals/EditCertModal';
import { ExpirationDate } from './ExpirationDate';
import { Footer } from './Footer';
import { IfAllowed } from '../../Auth/IfAllowed';
import { MemoryTable } from '../../Common/MemoryTable/MemoryTable';
import { NoPermission } from '../../Auth/NoPermission';
import { SigningCertificate } from '../../../redux/slices/signing/types';
import { UPDATE_CERTIFICATE_API } from '../../../redux/epics/signing/updateCertificateEpic';
import { usePermission } from '../../../hooks/usePermissions';

const action = (cert: SigningCertificate) => SHOW_EDIT_SIGNING_CERT_MODAL(cert.Id);

export const Certs = () => {
  const unless = !usePermission(DELETE_CERTIFICATE_API);
  return (
    <>
      <NoPermission
        item="certificates"
        apis={[CREATE_CERTIFICATE_API, UPDATE_CERTIFICATE_API, DELETE_CERTIFICATE_API]}
        style={{ margin: 15, marginBottom: 0 }}
      />
      <EditCertModal />
      <MemoryTable<SigningCertificate>
        actions={[
          <Actions />,
          <IfAllowed api={CREATE_CERTIFICATE_API}>
            <Create action={SHOW_EDIT_SIGNING_CERT_MODAL()} />
          </IfAllowed>,
        ]}
        columns={builder =>
          builder
            .STRING({ field: 'Name', human: 'Certificate', action })
            .STRING({ field: 'Description', action })
            .STRING({
              field: 'Hash',
              action,
              render: row => <span>{row.Hash.substring(0, 8)}&hellip;</span>,
            })
            .STRING({
              field: 'ExpirationDate',
              action,
              render: row => <ExpirationDate date={row.ExpirationDate} />,
            })
            .BOOLEAN({ field: 'SelfSigned', action })
            .VIRTUAL({
              render: row => (
                <Delete action={DELETE_CERTIFICATE(row)} item="certificate" name={row.Name} />
              ),
              unless,
            })
        }
        fetch={FETCH_SIGNING_DATA()}
        help={true}
        id="certificates"
        selectors={{
          data: state => state.signing.data.Certificates,
          error: state => state.signing.error,
          fetching: state => state.signing.fetching,
        }}
      />
      <Footer />
    </>
  );
};
