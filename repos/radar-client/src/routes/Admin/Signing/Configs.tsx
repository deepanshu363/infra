import { Actions } from './Actions';
import { Copy } from './Copy';
import { SigningPipelineModal } from './Modals/SigningPipelineModal';
import { Create } from './Create';
import { CREATE_CONFIG_API } from '../../../redux/epics/signing/createConfigEpic';
import { Delete } from './Delete';
import { DELETE_CONFIG_API } from '../../../redux/epics/signing/deleteConfigEpic';
import {
  DELETE_CONFIG,
  FETCH_SIGNING_DATA,
  SHOW_EDIT_SIGNING_CONFIG_MODAL,
} from '../../../redux/slices/signing';
import { EditConfigModal } from './Modals/EditConfigModal';
import { Footer } from './Footer';
import { IfAllowed } from '../../Auth/IfAllowed';
import { MemoryTable } from '../../Common/MemoryTable/MemoryTable';
import { NoPermission } from '../../Auth/NoPermission';
import { SigningConfig } from '../../../redux/slices/signing/types';
import { UPDATE_CONFIG_API } from '../../../redux/epics/signing/updateConfigEpic';
import { usePermission } from '../../../hooks/usePermissions';

const action = (config: SigningConfig) => SHOW_EDIT_SIGNING_CONFIG_MODAL(config.Id);

export const Configs = () => {
  const unless = !usePermission(DELETE_CONFIG_API);
  return (
    <>
      <NoPermission
        item="configurations"
        apis={[CREATE_CONFIG_API, UPDATE_CONFIG_API, DELETE_CONFIG_API]}
        style={{ margin: 15, marginBottom: 0 }}
      />
      <SigningPipelineModal />
      <EditConfigModal />
      <MemoryTable<SigningConfig>
        actions={[
          <Actions />,
          <IfAllowed api={CREATE_CONFIG_API}>
            <Create action={SHOW_EDIT_SIGNING_CONFIG_MODAL()} />
          </IfAllowed>,
        ]}
        columns={builder =>
          builder
            .STRING({ field: 'Name', human: 'Configuration', action })
            .STRING({ field: 'TypeName', human: 'Type', action })
            .NULLABLE_STRING({ field: 'CustomCert', action })
            .STRING({ field: 'CertificateName', human: 'Certificate', action })
            .VIRTUAL({ render: row => <Copy config={row} /> })
            .VIRTUAL({
              render: row => <Delete action={DELETE_CONFIG(row)} item="config" name={row.Name} />,
              unless,
            })
        }
        fetch={FETCH_SIGNING_DATA()}
        help={true}
        id="configurations"
        selectors={{
          data: state => state.signing.data.Configs,
          error: state => state.signing.error,
          fetching: state => state.signing.fetching,
        }}
      />
      <Footer />
    </>
  );
};
