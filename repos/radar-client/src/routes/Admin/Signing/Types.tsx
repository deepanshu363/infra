import { Actions } from './Actions';
import { Create } from './Create';
import { CREATE_TYPE_API } from '../../../redux/epics/signing/createTypeEpic';
import { Delete } from './Delete';
import { DELETE_TYPE_API } from '../../../redux/epics/signing/deleteTypeEpic';
import {
  DELETE_TYPE,
  FETCH_SIGNING_DATA,
  SHOW_EDIT_SIGNING_TYPE_MODAL,
} from '../../../redux/slices/signing';
import { EditTypeModal } from './Modals/EditTypeModal';
import { Footer } from './Footer';
import { IfAllowed } from '../../Auth/IfAllowed';
import { MemoryTable } from '../../Common/MemoryTable/MemoryTable';
import { NoPermission } from '../../Auth/NoPermission';
import { SigningType } from '../../../redux/slices/signing/types';
import { UPDATE_TYPE_API } from '../../../redux/epics/signing/updateTypeEpic';
import { usePermission } from '../../../hooks/usePermissions';

const action = (type: SigningType) => SHOW_EDIT_SIGNING_TYPE_MODAL(type.Id);

export const Types = () => {
  const unless = !usePermission(DELETE_TYPE_API);
  return (
    <>
      <NoPermission
        item="types"
        apis={[CREATE_TYPE_API, UPDATE_TYPE_API, DELETE_TYPE_API]}
        style={{ margin: 15, marginBottom: 0 }}
      />
      <EditTypeModal />
      <MemoryTable<SigningType>
        actions={[
          <Actions />,
          <IfAllowed api={CREATE_TYPE_API}>
            <Create action={SHOW_EDIT_SIGNING_TYPE_MODAL()} />
          </IfAllowed>,
        ]}
        columns={builder =>
          builder
            .STRING({ field: 'Name', human: 'Type', action })
            .STRING({ field: 'Description', action })
            .STRING({ field: 'HostedOn', action })
            .STRING({ field: 'ServiceName', human: 'Service', action })
            .VIRTUAL({
              render: row => <Delete action={DELETE_TYPE(row)} item="type" name={row.Name} />,
              unless,
            })
        }
        fetch={FETCH_SIGNING_DATA()}
        help={true}
        id="types"
        selectors={{
          data: state => state.signing.data.Types,
          error: state => state.signing.error,
          fetching: state => state.signing.fetching,
        }}
      />
      <Footer />
    </>
  );
};
