using Microsoft.Extensions.Time.Testing;
using NSubstitute;
using RadarBackend.Configuration;
using RadarBackend.Exceptions.impl;
using RadarBackend.Mocks;
using RadarBackend.Models.Entities;
using RadarBackend.Repositories;
using RadarBackend.Services.impl;

namespace RadarTests.Services
{
    public class MembershipServiceTest
    {
        private class TestBundle
        {
            public required IAuthenticationConfiguration Configuration { get; set; }
            public required IMembershipRepository Repository { get; set; }
            public required MembershipService Service { get; set; }
        }

        private static TestBundle GetBundle()
        {
            var authenticationConfiguration = Dependencies.GetInstance<IAuthenticationConfiguration>();
            var membershipRepository = Dependencies.GetInstance<IMembershipRepository>();
            return new TestBundle
            {
                Configuration = authenticationConfiguration,
                Repository = membershipRepository,
                Service = new MembershipService(authenticationConfiguration, membershipRepository, new FakeTimeProvider()),
            };
        }

        #region Unit Tests for GetUser

        [Test]
        public void GetUserTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetUser("test user name 1401");
            JsonAssert.AreEqual(UserMocks.GetUser(), actual!);
        }

        #endregion

        #region Unit Tests for EnsureUser

        [Test]
        public void EnsureUserCreatesNewUser()
        {
            var bundle = GetBundle();
            bundle.Repository.SaveUser(Arg.Any<User>()).Returns(x => x.Arg<User>());
            var result = bundle.Service.EnsureUser(
                "test user name 1401",
                "test user email 1401",
                "test user wwid 1401",
                "test cost center 1401",
                "test business group 1401",
                "test business unit 1401"
            );
            Assert.AreEqual("test user name 1401", result.Username);
            Assert.AreEqual("test user email 1401", result.Email);
            Assert.AreEqual("test user wwid 1401", result.Wwid);
            Assert.AreEqual("test cost center 1401", result.CostCenter);
            Assert.AreEqual("test business group 1401", result.BusinessGroup);
            Assert.AreEqual("test business unit 1401", result.BusinessUnit);
            Assert.AreEqual("test user login 1401", result.BuildSystemLogin);
            bundle.Repository.Received(1).SaveUser(Arg.Any<User>());
        }

        [Test]
        public void EnsureUserDoesNotExistAndSignupDisabled()
        {
            var bundle = GetBundle();
            bundle.Configuration.IsSignupEnabled.Returns(false);
            var ex = Assert.Throws<ForbiddenException>(() =>
                bundle.Service.EnsureUser("invalid", "invalid", "invalid", "invalid", "invalid", "invalid")
            );
            Assert.AreEqual("User signup is disabled, contact the system administrator.", ex.Message);
            bundle.Repository.DidNotReceive().SaveUser(Arg.Any<User>());
        }

        [Test]
        public void EnsureUserExistingUserFoundByEmail()
        {
            var bundle = GetBundle();
            var result = bundle.Service.EnsureUser(
                "",
                "test user email 1401@domain.com",
                "test user wwid 1401",
                "test cost center 1401",
                "test business group 1401",
                "test business unit 1401"
            );
            Assert.AreEqual("test user email 1401", result.Username);
        }

        [Test]
        public void EnsureUserExistingUserFoundByWwid()
        {
            var bundle = GetBundle();
            var result = bundle.Service.EnsureUser(
                "test user name 1402",
                "test user email 1402",
                "test user wwid 1401",
                "test cost center 1402",
                "test business group 1402",
                "test business unit 1402"
            );
            Assert.AreEqual("test user name 1402", result.Username);
            Assert.AreEqual("test user email 1402", result.Email);
            Assert.AreEqual("test cost center 1402", result.CostCenter);
            Assert.AreEqual("test user wwid 1401", result.Wwid);
            Assert.AreEqual("test business group 1402", result.BusinessGroup);
            Assert.AreEqual("test business unit 1402", result.BusinessUnit);
        }

        [Test]
        public void EnsureUserExistingUserFoundByUsername()
        {
            var bundle = GetBundle();
            var result = bundle.Service.EnsureUser(
                "test user name 1401",
                "test user email 1402",
                "test user wwid 1402",
                "test cost center 1402",
                "test business group 1402",
                "test business unit 1402"
            );
            Assert.AreEqual("test user name 1401", result.Username);
            Assert.AreEqual("test user email 1402", result.Email);
            Assert.AreEqual("test cost center 1402", result.CostCenter);
            Assert.AreEqual("test user wwid 1401", result.Wwid);
            Assert.AreEqual("test business group 1402", result.BusinessGroup);
            Assert.AreEqual("test business unit 1402", result.BusinessUnit);
        }

        [Test]
        public void EnsureUserIsServiceAccount()
        {
            var bundle = GetBundle();
            var result = bundle.Service.EnsureUser(
                "test user name 1405",
                "test user email 1401",
                "invalid",
                "test cost center 1401",
                "test business group 1401",
                "test business unit 1401"
            );
            Assert.AreEqual("test user name 1405", result.Username);
            Assert.AreEqual("test user email 1405", result.Email);
            Assert.AreEqual("test cost center 1405", result.CostCenter);
            Assert.AreEqual("test user wwid 1405", result.Wwid);
            Assert.AreEqual("test business group 1405", result.BusinessGroup);
            Assert.AreEqual("test business unit 1405", result.BusinessUnit);
        }

        [Test]
        public void EnsureUserUpdateUsernameWithEmptyEmail()
        {
            var bundle = GetBundle();
            var result = bundle.Service.EnsureUser(
                "test user name 1401",
                "",
                "test user wwid 1402",
                "test cost center 1402",
                "test business group 1402",
                "test business unit 1402"
            );
            Assert.AreEqual("test user name 1401", result.Username);
            Assert.AreEqual("test user email 1401", result.Email);
            Assert.AreEqual("test cost center 1402", result.CostCenter);
            Assert.AreEqual("test user wwid 1401", result.Wwid);
            Assert.AreEqual("test business group 1402", result.BusinessGroup);
            Assert.AreEqual("test business unit 1402", result.BusinessUnit);
        }

        #endregion

        #region Unit Tests for GetGroups

        [Test]
        public void GetGroupsTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetGroups();
            JsonAssert.AreEqual(UserMocks.GetGroupCountsDto(), actual);
        }

        #endregion

        #region Unit Tests for GetGroupById

        [Test]
        public void GetGroupByIdSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetGroupById(2001);
            JsonAssert.AreEqual(UserMocks.GetUserGroupDto(), actual!);
        }

        [Test]
        public void GetGroupByIdNotFound()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetGroupById(0);
            Assert.IsNull(actual);
        }

        #endregion

        #region Unit Tests for GetGroupByName

        [Test]
        public void GetGroupByNameSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetGroupByName("test group name 2001");
            JsonAssert.AreEqual(UserMocks.GetUserGroupDto(), actual!);
        }

        [Test]
        public void GetGroupByNameNotFound()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetGroupByName("invalid");
            Assert.IsNull(actual);
        }

        #endregion

        #region Unit Tests for EditGroup

        [Test]
        public void EditGroupTest()
        {
            var bundle = GetBundle();
            bundle.Service.EditGroup(2001, "test group name 2001", 1401);
            bundle.Repository.Received().EditGroup(2001, "test group name 2001", 1401);
        }

        #endregion

        #region Unit Tests for DeleteGroup

        [Test]
        public void DeleteGroupTest()
        {
            var bundle = GetBundle();
            bundle.Service.DeleteGroup(2001);
            bundle.Repository.Received().DeleteGroup(2001);
        }

        #endregion

        #region Unit Tests for GetProductGroupById

        [Test]
        public void GetProductGroupByIdSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetProductGroupById(2101);
            JsonAssert.AreEqual(UserMocks.GetProductGroupDto(), actual!);
        }

        [Test]
        public void GetProductGroupByIdNotFound()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetProductGroupById(0);
            Assert.IsNull(actual);
        }

        #endregion

        #region Unit Tests for GetProductGroupByName

        [Test]
        public void GetProductGroupByNameSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetProductGroupByName("test product group name 2101");
            JsonAssert.AreEqual(UserMocks.GetProductGroupDto(), actual!);
        }

        [Test]
        public void GetProductGroupByNameNotFound()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetProductGroupByName("invalid");
            Assert.IsNull(actual);
        }

        #endregion

        #region Unit Tests for EditProductGroup

        [Test]
        public void EditProductGroupTest()
        {
            var bundle = GetBundle();
            bundle.Service.EditProductGroup(2101, "test product group name 2101", 1401);
            bundle.Repository.Received().EditProductGroup(2101, "test product group name 2101", 1401);
        }

        #endregion

        #region Unit Tests for DeleteProductGroup

        [Test]
        public void DeleteProductGroupTest()
        {
            var bundle = GetBundle();
            bundle.Service.DeleteProductGroup(2101);
            bundle.Repository.Received().DeleteProductGroup(2101);
        }

        #endregion

        #region Unit Tests for GetUsers

        [Test]
        public void GetUsersTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetUsers();
            JsonAssert.AreEqual(UserMocks.GetUserDtos(), actual);
        }

        #endregion

        #region Unit Tests for GetLdapUsers

        [Test]
        public void GetLdapUsersTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetLdapUsers(new int[] { 1401, 1402, 1403 });
            JsonAssert.AreEqual(UserMocks.GetUsers(), actual);
            bundle.Repository.Received().GetLDAPUsersByIds(Arg.Any<int[]>());
        }

        #endregion

        #region Unit Tests for AddUsersToGroup

        [Test]
        public void AddUsersToGroupTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.AddUsersToGroup(new int[] { 1402 }, 2001, 1401);
            Assert.IsTrue(actual);
            bundle.Repository.Received().AddUsersToGroup(Arg.Any<int[]>(), 2001, 1401);
        }

        #endregion

        #region Unit Tests for RemoveUsersFromGroup

        [Test]
        public void RemoveUsersFromGroupTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.RemoveUsersFromGroup(new int[] { 1402 }, 2001);
            Assert.IsTrue(actual);
            bundle.Repository.Received().RemoveUsersFromGroup(Arg.Any<int[]>(), 2001);
        }

        #endregion

        #region Unit Tests for AddPermissionsToGroup

        [Test]
        public void AddPermissionsToGroupTest()
        {
            var bundle = GetBundle();
            bundle.Service.AddPermissionsToGroup(new string[] { "test permission" }, 2001, 1401);
            bundle.Repository.Received().AddPermissionsToGroup(Arg.Any<string[]>(), 2001, 1401);
        }

        #endregion

        #region Unit Tests for RemovePermissionsFromGroup

        [Test]
        public void RemovePermissionsFromGroupTest()
        {
            var bundle = GetBundle();
            bundle.Service.RemovePermissionsFromGroup(new string[] { "test permission" }, 2001);
            bundle.Repository.Received().RemovePermissionsFromGroup(Arg.Any<string[]>(), 2001);
        }

        #endregion

        #region Unit Tests for GetUsers

        [Test]
        public void GetUsersInProductTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetUsersInProduct(1501);
            JsonAssert.AreEqual(UserMocks.GetProductUserDtos(), actual);
        }

        #endregion

        #region Unit Tests for AddUsersToProduct

        [Test]
        public void AddUsersToProductTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.AddUsersToProduct(new int[] { 1402 }, 1501, 1401);
            Assert.IsTrue(actual);
            bundle.Repository.Received().AddUsersToProduct(Arg.Any<int[]>(), 1501, 1401);
        }

        #endregion

        #region Unit Tests for RemoveUsersFromProduct

        [Test]
        public void RemoveUsersFromProductTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.RemoveUsersFromProduct(new int[] { 1402 }, 1501);
            Assert.IsTrue(actual);
            bundle.Repository.Received().RemoveUsersFromProduct(Arg.Any<int[]>(), 1501);
        }

        #endregion

        #region Unit Tests for SaveGroup

        [Test]
        public void SaveGroupTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.SaveGroup(UserMocks.GetGroup());
            JsonAssert.AreEqual(2004, actual);
        }

        #endregion

        #region Unit Tests for SaveProductGroup

        [Test]
        public void SaveProductGroupTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.SaveProductGroup(UserMocks.GetProductGroup());
            JsonAssert.AreEqual(2104, actual);
        }

        #endregion

        #region Unit Tests for UpdateProductGroupUser

        [Test]
        public void UpdateProductGroupUserTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.UpdateProductGroupUser(1402, 1501, 2101, 1401);
            Assert.IsTrue(actual);
        }

        #endregion

        #region Unit Tests for AddPermissionsToProductGroup

        [Test]
        public void AddPermissionsToProductGroupTest()
        {
            var bundle = GetBundle();
            bundle.Service.AddPermissionsToProductGroup(new string[] { "test permission" }, 2101, 1401);
            bundle.Repository.Received().AddPermissionsToProductGroup(Arg.Any<string[]>(), 2101, 1401);
        }

        #endregion

        #region Unit Tests for RemovePermissionsFromProductGroup

        [Test]
        public void RemovePermissionsFromProductGroupTest()
        {
            var bundle = GetBundle();
            bundle.Service.RemovePermissionsFromProductGroup(new string[] { "test permission" }, 2101);
            bundle.Repository.Received().RemovePermissionsFromProductGroup(Arg.Any<string[]>(), 2101);
        }

        #endregion

        #region Unit Tests for GetGroupsByUser

        [Test]
        public void GetGroupsByUserTest()
        {
            var bundle = GetBundle();
            var groupUsers = new List<GroupUser> { new GroupUser { Id = 123 } };
            bundle.Repository.GetGroupsByUser(1401).Returns(groupUsers);
            var actual = bundle.Service.GetGroupsByUser(1401);
            JsonAssert.AreEqual(groupUsers, actual);
            bundle.Repository.Received().GetGroupsByUser(1401);
        }

        #endregion

        #region Unit Tests for GetGroupsByPermission

        [Test]
        public void GetGroupsByPermissionTest()
        {
            var bundle = GetBundle();
            var groupPermissions = new List<GroupPermission> { new GroupPermission { Id = 123 } };
            bundle.Repository.GetGroupsByPermission("test permission").Returns(groupPermissions);
            var actual = bundle.Service.GetGroupsByPermission("test permission");
            JsonAssert.AreEqual(groupPermissions, actual);
            bundle.Repository.Received().GetGroupsByPermission("test permission");
        }

        #endregion

        #region Unit Tests for GetProductGroupsByPermission

        [Test]
        public void GetProductGroupsByPermissionTest()
        {
            var bundle = GetBundle();
            var groupPermissions = new List<ProductGroupPermission> { new ProductGroupPermission { Id = 123 } };
            bundle.Repository.GetProductGroupsByPermission("test permission").Returns(groupPermissions);
            var actual = bundle.Service.GetProductGroupsByPermission("test permission");
            JsonAssert.AreEqual(groupPermissions, actual);
            bundle.Repository.Received().GetProductGroupsByPermission("test permission");
        }

        #endregion

        #region Unit Tests for GetProductGroupUserByProductAndGroupAndUser

        [Test]
        public void GetProductGroupUserByProductAndGroupAndUserTest()
        {
            var bundle = GetBundle();
            var user = new ProductGroupUser { Id = 123 };
            bundle.Repository.GetProductGroupUserByProductAndGroupAndUser(1501, 2101, 1401).Returns(user);
            var actual = bundle.Service.GetProductGroupUserByProductAndGroupAndUser(1501, 2101, 1401);
            JsonAssert.AreEqual(user, actual!);
            bundle.Repository.Received().GetProductGroupUserByProductAndGroupAndUser(1501, 2101, 1401);
        }

        #endregion

        #region Unit Tests for RemoveAllPermissionsFromGroup

        [Test]
        public void RemoveAllPermissionsFromGroupTest()
        {
            var bundle = GetBundle();
            bundle.Service.RemoveAllPermissionsFromGroup(2001);
            bundle.Repository.Received().RemoveAllPermissionsFromGroup(2001);
        }

        #endregion

        #region Unit Tests for RemoveAllUsersFromGroup

        [Test]
        public void RemoveAllUsersFromGroupTest()
        {
            var bundle = GetBundle();
            bundle.Service.RemoveAllUsersFromGroup(2001);
            bundle.Repository.Received().RemoveAllUsersFromGroup(2001);
        }

        #endregion

        #region Unit Tests for RemoveAllPermissionsFromProductGroup

        [Test]
        public void RemoveAllPermissionsFromProductGroupTest()
        {
            var bundle = GetBundle();
            bundle.Service.RemoveAllPermissionsFromProductGroup(2101);
            bundle.Repository.Received().RemoveAllPermissionsFromProductGroup(2101);
        }

        #endregion

        #region Unit Tests for RemoveAllUsersFromProductGroup

        [Test]
        public void RemoveAllUsersFromProductGroupTest()
        {
            var bundle = GetBundle();
            bundle.Service.RemoveAllUsersFromProductGroup(2101);
            bundle.Repository.Received().RemoveAllUsersFromProductGroup(2101);
        }

        #endregion

        #region Unit Tests for GetProductGroupsByUserId

        [Test]
        public void GetProductGroupsByUserIdTest()
        {
            var bundle = GetBundle();
            var groups = new List<ProductGroup> { new ProductGroup { Id = 123 } };
            var repository = Dependencies.GetInstance<IMembershipRepository>();
            bundle.Repository.GetProductGroupsByUserId(1401).Returns(groups);
            var actual = bundle.Service.GetProductGroupsByUserId(1401);
            JsonAssert.AreEqual(groups, actual!);
            bundle.Repository.Received().GetProductGroupsByUserId(1401);
        }

        #endregion

        #region Unit Tests for GetServiceAccountForProduct

        [Test]
        public void GetServiceAccountForProductExists()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetServiceAccountForProduct(new Product { ServiceAccountId = 1401 });
            JsonAssert.AreEqual(UserMocks.GetUser(), actual);
            bundle.Repository.Received().GetUser(1401);
        }

        [Test]
        public void GetServiceAccountForProductDoesNotExist()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetServiceAccountForProduct(ProductMocks.GetProduct())!;
            JsonAssert.AreEqual("RadarServiceAccount(test product short name 1501)", actual.Username);
            JsonAssert.AreEqual(true, actual.IsServiceAccount);
            bundle.Repository.Received().SetServiceAccount(1501, 0);
            bundle.Repository.Received().AddUsersToProduct(Arg.Is<int[]>(list => list.Length == 1 && list[0] == 0), 1501, 1);
        }

        #endregion

        #region Unit Tests for UpdateLastLogin

        [Test]
        public void UpdateLastLogin()
        {
            var bundle = GetBundle();
            bundle.Service.UpdateLastLogin("test user name 1401");
            bundle.Repository.Received().UpdateLastLogin("test user name 1401");
        }

        #endregion

        #region Unit Tests for AdminWillExistAfterRemoval

        [Test]
        public void AdminWillExistAfterRemovalTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.AdminWillExistAfterRemoval(1501, new int[] { 1401, 1402, 1403 });
            Assert.IsTrue(actual);
            bundle.Repository.Received().AdminWillExistAfterRemoval(1501, Arg.Any<int[]>());
        }

        #endregion

        #region Unit Tests for AdminWillExistAfterUpdate

        [Test]
        public void AdminWillExistAfterUpdateTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.AdminWillExistAfterUpdate(1501, 1401);
            Assert.IsTrue(actual);
            bundle.Repository.Received().AdminWillExistAfterUpdate(1501, 1401);
        }

        #endregion
    }
}
