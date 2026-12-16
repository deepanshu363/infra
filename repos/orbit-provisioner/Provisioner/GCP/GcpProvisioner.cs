using System.Text.Json;
using Provisioner.Config;
using Provisioner.Libraries;
using Provisioner.Libraries.Gce;
using Provisioner.Models.Operations;

namespace Provisioner.Gcp
{
    public class GcpProvisioner(
        IAmqpWrapper amqp,
        IGceTemplateUtils gceTemplateUtils,
        IGceInstanceUtils gceInstanceUtils,
        ISsh ssh,
        IRadar radar,
        ILogger<GcpProvisioner> logger,
        IValidator validator
    ) : IProvisioner
    {
        public async Task ProvisionVM(MachineProvisionRequest vm)
        {
            try
            {
                logger.LogDebug("Started virtual machine provisioning.");
                validator.ValidateProvision(vm);
                await radar.ReportSuccessAsync(vm.Id, "Provisioning", null, "provisioning");
                var instanceTemplate = gceTemplateUtils.GetInstanceTemplate(
                    vm.Name + "-" + vm.Version.Replace(".", "-")
                );
                await gceInstanceUtils.CreateInstanceFromTemplate(
                    vm.VMName,
                    vm.VMSize,
                    instanceTemplate
                );
                string ip = gceInstanceUtils.GetIpAddress(vm.VMName);
                await radar.ReportSuccessAsync(vm.Id, "Provisioning", ip, "provisioning");
                if (vm.Active)
                {
                    logger.LogDebug("Done provisioning. Calling configure service.");
                    vm.Action = "CONFIGURE";
                    var msg = JsonSerializer.SerializeToUtf8Bytes(vm);
                    amqp.SendMessage(Queues.CONFIGURE, msg);
                }
                else
                {
                    await radar.ReportSuccessAsync(vm.Id, "StandBy", ip, "provisioning");
                    logger.LogDebug("Done provisioning. Leaving inactive instance in stand by.");
                }
            }
            catch (Exception err)
            {
                logger.LogError(err, "Failed to provision virtual machine.");
                await radar.ReportErrorAsync(
                    vm.Id,
                    "Failed to provision virtual machine.",
                    "provisioning"
                );
            }
        }

        public async Task DestroyVM(MachineOperationRequest vm)
        {
            try
            {
                logger.LogDebug("Started virtual machine destruction.");
                validator.ValidateOperation(vm);
                await gceInstanceUtils.DeleteInstance(vm.VMName);
                logger.LogDebug("Completed virtual machine destruction.");
            }
            catch (Exception err)
            {
                logger.LogError(err, "Failed to destroy virtual machine.");
                await radar.ReportErrorAsync(
                    vm.Id,
                    "Failed to destroy virtual machine.",
                    "destroying"
                );
            }
        }

        public async Task ConfigureVM(MachineConfigureRequest vm)
        {
            try
            {
                logger.LogDebug("Started virtual machine configuration.");
                validator.ValidateConfigure(vm);
                await radar.ReportSuccessAsync(vm.Id, "Configuring", null, "configuring");
                var ip = gceInstanceUtils.GetIpAddress(vm.VMName);
                await ssh.UploadAsync(ip, vm);
                await ssh.ExecuteAsync(ip, "chmod 600 /home/orbit/payload.json");
                var result = await ssh.ExecuteAsync(
                    ip,
                    "cd /home/orbit && ./configure.py | tee /tmp/configure.log"
                );
                await radar.ReportSuccessAsync(vm.Id, "Ready", null, "configuring");
                logger.LogDebug($"Completed virtual machine configuration. Output:\n{result}");
            }
            catch (Exception err)
            {
                logger.LogError(err, "Failed to configure virtual machine.");
                await radar.ReportErrorAsync(
                    vm.Id,
                    "Failed to configure virtual machine.",
                    "configuring"
                );
            }
        }

        public async Task RebootVM(MachineOperationRequest vm)
        {
            try
            {
                logger.LogDebug("Started virtual machine restart.");
                validator.ValidateOperation(vm);
                await radar.ReportSuccessAsync(vm.Id, "Restarting", null, "restarting");
                await gceInstanceUtils.StopInstance(vm.VMName);
                await gceInstanceUtils.StartInstance(vm.VMName);
                await radar.ReportSuccessAsync(vm.Id, "Ready", null, "restarting");
                logger.LogDebug("Completed virtual machine restart.");
            }
            catch (Exception err)
            {
                logger.LogError(err, "Failed to restart virtual machine.");
                await radar.ReportErrorAsync(
                    vm.Id,
                    "Failed to restart virtual machine.",
                    "restarting"
                );
            }
        }
    }
}
