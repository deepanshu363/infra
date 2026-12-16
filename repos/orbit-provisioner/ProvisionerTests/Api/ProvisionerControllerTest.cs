using System;
using System.Collections.Generic;
using System.Linq;
using System.Text;
using System.Threading.Tasks;
using Microsoft.AspNetCore.Mvc;
using Microsoft.Extensions.Logging;
using Provisioner;
using Provisioner.Api;
using Provisioner.Config;
using Provisioner.Exceptions.impl;
using Provisioner.Gcp;
using Provisioner.Libraries;
using Provisioner.Libraries.Gce;
using Provisioner.Models;
using Provisioner.Models.Operations;

namespace ProvisionerTests.Api
{
    public class ProvisionerControllerTest
    {
        [Test]
        public void HomeLink()
        {
            var mocker = new AutoSubstitute();
            var controller = mocker.CreateInstance<ProvisionerController>();
            var result = controller.HomeLink();
            Assert.IsInstanceOf<ActionResult<string>>(result);
            Assert.AreEqual("Unauthorized access to this system is prohibited.", result.Value);
        }

        [Test]
        public void ProvisionSuccess()
        {
            var mocker = new AutoSubstitute();
            var controller = mocker.CreateInstance<ProvisionerController>();
            controller.Provision(Mocks.GetProvision());
            mocker
                .GetSubstituteFor<IAmqpWrapper>()
                .Received(1)
                .SendMessage("provision", Arg.Any<byte[]>());
            mocker
                .GetSubstituteFor<IValidator>()
                .Received(1)
                .ValidateProvision(Arg.Any<MachineProvisionRequest>());
        }

        [Test]
        public void DestroySuccess()
        {
            var mocker = new AutoSubstitute();
            var controller = mocker.CreateInstance<ProvisionerController>();
            controller.Destroy(Mocks.GetOperation());
            mocker
                .GetSubstituteFor<IAmqpWrapper>()
                .Received(1)
                .SendMessage("destroy", Arg.Any<byte[]>());
            mocker
                .GetSubstituteFor<IValidator>()
                .Received(1)
                .ValidateOperation(Arg.Any<MachineOperationRequest>());
        }

        [Test]
        public void ConfigureSuccess()
        {
            var mocker = new AutoSubstitute();
            var controller = mocker.CreateInstance<ProvisionerController>();
            controller.Configure(Mocks.GetConfigure());
            mocker
                .GetSubstituteFor<IAmqpWrapper>()
                .Received(1)
                .SendMessage("configure", Arg.Any<byte[]>());
            mocker
                .GetSubstituteFor<IValidator>()
                .Received(1)
                .ValidateConfigure(Arg.Any<MachineConfigureRequest>());
        }

        [Test]
        public void RebootSuccess()
        {
            var mocker = new AutoSubstitute();
            var controller = mocker.CreateInstance<ProvisionerController>();
            controller.Reboot(Mocks.GetOperation());
            mocker
                .GetSubstituteFor<IAmqpWrapper>()
                .Received(1)
                .SendMessage("restart", Arg.Any<byte[]>());
            mocker
                .GetSubstituteFor<IValidator>()
                .Received(1)
                .ValidateOperation(Arg.Any<MachineOperationRequest>());
        }

        [Test]
        public void VmTemplatesSuccess()
        {
            var mocker = new AutoSubstitute();
            var controller = mocker.CreateInstance<ProvisionerController>();
            mocker
                .GetSubstituteFor<IGceTemplateUtils>()
                .GetOrbitTemplates()
                .Returns(Mocks.GetTemplates());
            var result = controller.Templates();
            JsonAssert.AreEqual(Mocks.GetTemplates(), result);
        }
    }
}
