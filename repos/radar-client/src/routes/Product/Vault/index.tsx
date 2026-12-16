import capitalize from 'lodash/capitalize';
import lowerCase from 'lodash/lowerCase';
import { BooleanField } from './BooleanField';
import { Create } from './Actions/Create';
import { CREATE_CREDENTIAL_API } from '../../../redux/epics/vault/createCredentialEpic';
import { Credential } from '../../../redux/slices/vault/types';
import { Delete } from './Actions/Delete';
import { DELETE_CREDENTIAL_API } from '../../../redux/epics/vault/deleteCredentialEpic';
import { FETCH_CREDENTIALS } from '../../../redux/slices/vault';
import { Footer } from './Footer';
import { IfAllowed } from '../../Auth/IfAllowed';
import { MemoryTable } from '../../Common/MemoryTable/MemoryTable';
import { NoPermission } from '../../Auth/NoPermission';
import { SHOW_EDIT_CREDENTIAL_MODAL } from '../../../redux/slices/modals';
import { UPDATE_CREDENTIAL_API } from '../../../redux/epics/vault/updateCredentialEpic';
import { useAppSelector } from '../../../hooks/useSelector';
import { usePermission } from '../../../hooks/usePermissions';
import { Warning } from './Warning';

export const Vault = () => {
  const productId = useAppSelector(state => state.product.id);
  const unless = !usePermission(DELETE_CREDENTIAL_API, productId);
  const action = (credential: Credential) => SHOW_EDIT_CREDENTIAL_MODAL(credential);
  return (
    <div>
      <NoPermission
        item="credentials"
        apis={[CREATE_CREDENTIAL_API, UPDATE_CREDENTIAL_API, DELETE_CREDENTIAL_API]}
        productId={productId}
        style={{ margin: 15, marginBottom: 0 }}
      />
      <Warning />
      <MemoryTable<Credential>
        id="credentials"
        fetch={FETCH_CREDENTIALS(productId)}
        help={true}
        actions={[
          <IfAllowed api={CREATE_CREDENTIAL_API} productId={productId}>
            <Create />
          </IfAllowed>,
        ]}
        columns={builder =>
          builder
            .STRING({ field: 'Id', action })
            .STRING({
              field: 'Type',
              render: (row, key) => capitalize(lowerCase(String(row[key]))),
              action,
            })
            .NULLABLE_STRING({ field: 'Description', action })
            .NULLABLE_STRING({ field: 'Username', action })
            .BOOLEAN({
              field: 'Optional',
              render: (row, key) => <BooleanField value={Boolean(row[key])} />,
              action,
            })
            .BOOLEAN({
              field: 'Custom',
              render: (row, key) => <BooleanField value={Boolean(row[key])} />,
              action,
            })
            .BOOLEAN({
              field: 'Available',
              render: (row, key) => <BooleanField value={Boolean(row[key])} />,
              action,
            })
            .VIRTUAL({
              render: credential => <Delete credential={credential} />,
              unless,
            })
        }
        selectors={{
          data: state => state.vault.data,
          error: state => state.vault.error,
          fetching: state => state.vault.fetching,
        }}
      />
      <Footer />
    </div>
  );
};
