using System;
using System.Collections.Generic;
using System.Linq;
using System.Text;
using System.Threading.Tasks;
using Provisioner.Api;
using Provisioner.Exceptions.impl;
using Provisioner.Libraries.impl;
using Provisioner.Models.Operations;

namespace ProvisionerTests.Libraries
{
    public class ValidatorTests
    {
        [Test]
        public void ValidateProvision_IdInvalid()
        {
            var model = Mocks.GetProvision();
            model.Id = 0;
            var ex = Assert.Throws<ValidationException>(() =>
                new Validator().ValidateProvision(model)
            );
            Assert.AreEqual("Invalid server id", ex.Message);
        }

        [Test]
        public void ValidateProvision_NameMissing()
        {
            var model = Mocks.GetProvision();
            model.Name = string.Empty;
            var ex = Assert.Throws<ValidationException>(() =>
                new Validator().ValidateProvision(model)
            );
            Assert.AreEqual("Invalid template name.", ex.Message);
        }

        [Test]
        public void ValidateProvision_Valid()
        {
            var model = Mocks.GetProvision();
            Assert.DoesNotThrow(() => new Validator().ValidateProvision(model));
        }

        [Test]
        public void ValidateConfiguration_InvalidAction()
        {
            var model = Mocks.GetConfigure();
            model.Action = "INVALID";
            var ex = Assert.Throws<ValidationException>(() =>
                new Validator().ValidateConfigure(model)
            );
            Assert.AreEqual(
                "Received action 'INVALID', valid actions are: 'CONFIGURE, RECONFIGURE, RENAME'.",
                ex.Message
            );
        }

        [Test]
        public void ValidateOperation_VMNameMissing()
        {
            var model = Mocks.GetOperation();
            model.VMName = string.Empty;
            var ex = Assert.Throws<ValidationException>(() =>
                new Validator().ValidateOperation(model)
            );
            Assert.AreEqual("Invalid VM name", ex.Message);
        }

        [Test]
        public void ValidateOperation_Valid()
        {
            Assert.DoesNotThrow(() => new Validator().ValidateOperation(Mocks.GetOperation()));
        }
    }
}
