import { Actions } from './Actions';
import { Create } from './Create';
import { CREATE_SERVICE_API } from '../../../redux/epics/signing/createServiceEpic';
import { Delete } from './Delete';
import { DELETE_SERVICE_API } from '../../../redux/epics/signing/deleteServiceEpic';
import {
  DELETE_SERVICE,
  FETCH_SIGNING_DATA,
  SHOW_EDIT_SIGNING_SERVICE_MODAL,
} from '../../../redux/slices/signing';
import { EditServiceModal } from './Modals/EditServiceModal';
import { Footer } from './Footer';
import { IfAllowed } from '../../Auth/IfAllowed';
import { MemoryTable } from '../../Common/MemoryTable/MemoryTable';
import { NoPermission } from '../../Auth/NoPermission';
import { SigningService } from '../../../redux/slices/signing/types';
import { UPDATE_SERVICE_API } from '../../../redux/epics/signing/updateServiceEpic';
import { usePermission } from '../../../hooks/usePermissions';

const action = (service: SigningService) => SHOW_EDIT_SIGNING_SERVICE_MODAL(service.Id);

export const Services = () => {
  const unless = !usePermission(DELETE_SERVICE_API);
  return (
    <>
      <NoPermission
        item="services"
        apis={[CREATE_SERVICE_API, UPDATE_SERVICE_API, DELETE_SERVICE_API]}
        style={{ margin: 15, marginBottom: 0 }}
      />
      <EditServiceModal />
      <MemoryTable<SigningService>
        actions={[
          <Actions />,
          <IfAllowed api={CREATE_SERVICE_API}>
            <Create action={SHOW_EDIT_SIGNING_SERVICE_MODAL()} />
          </IfAllowed>,
        ]}
        columns={builder =>
          builder
            .STRING({ field: 'Name', human: 'Service', action })
            .STRING({ field: 'Description', action })
            .STRING({ field: 'Url', action })
            .BOOLEAN({ field: 'IsCloud', action })
            .VIRTUAL({
              render: row => <Delete action={DELETE_SERVICE(row)} item="service" name={row.Name} />,
              unless,
            })
        }
        fetch={FETCH_SIGNING_DATA()}
        help={true}
        id="services"
        selectors={{
          data: state => state.signing.data.Services,
          error: state => state.signing.error,
          fetching: state => state.signing.fetching,
        }}
      />
      <Footer />
    </>
  );
};
