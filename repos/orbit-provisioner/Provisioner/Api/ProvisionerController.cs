using System.Text.Json;
using Microsoft.AspNetCore.Mvc;
using Provisioner.Config;
using Provisioner.Exceptions.impl;
using Provisioner.Gcp;
using Provisioner.Libraries;
using Provisioner.Libraries.Gce;
using Provisioner.Models;
using Provisioner.Models.Operations;

namespace Provisioner.Api
{
    [ApiController]
    public class ProvisionerController(
        IAmqpWrapper amqp,
        IGceTemplateUtils gceTemplateUtils,
        IValidator validator,
        ITrace trace,
        ILogger<ProvisionerController> logger
    ) : ControllerBase
    {
        [HttpGet("/")]
        public ActionResult<string> HomeLink() =>
            "Unauthorized access to this system is prohibited.";

        [HttpPost("/image/provision")]
        public void Provision([FromBody] MachineProvisionRequest model)
        {
            model.RequestId = trace.GetRequestId();
            validator.ValidateProvision(model);
            var msg = JsonSerializer.SerializeToUtf8Bytes(model);
            logger.LogInformation("Publishing message to the provision queue.");
            amqp.SendMessage(Queues.PROVISION, msg);
        }

        [HttpPost("/image/destroy")]
        public void Destroy([FromBody] MachineOperationRequest model)
        {
            model.RequestId = trace.GetRequestId();
            validator.ValidateOperation(model);
            var msg = JsonSerializer.SerializeToUtf8Bytes(model);
            logger.LogInformation("Publishing message to the destroy queue.");
            amqp.SendMessage(Queues.DESTROY, msg);
        }

        [HttpPost("/image/configure")]
        public void Configure([FromBody] MachineConfigureRequest model)
        {
            model.RequestId = trace.GetRequestId();
            validator.ValidateConfigure(model);
            var msg = JsonSerializer.SerializeToUtf8Bytes(model);
            logger.LogInformation("Publishing message to the configure queue.");
            amqp.SendMessage(Queues.CONFIGURE, msg);
        }

        [HttpPost("/image/reboot")]
        public void Reboot([FromBody] MachineOperationRequest model)
        {
            model.RequestId = trace.GetRequestId();
            validator.ValidateOperation(model);
            var msg = JsonSerializer.SerializeToUtf8Bytes(model);
            logger.LogInformation("Publishing message to the restart queue.");
            amqp.SendMessage(Queues.RESTART, msg);
        }

        [HttpGet("/image/all")]
        public IEnumerable<OrbitTemplate> Templates()
        {
            var templates = gceTemplateUtils.GetOrbitTemplates();
            return templates;
        }
    }
}
