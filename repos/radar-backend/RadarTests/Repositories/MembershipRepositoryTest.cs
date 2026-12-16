using RadarBackend.Mocks;
using RadarBackend.Repositories.impl;

namespace RadarTests.Repositories
{
    public class MembershipRepositoryTest
    {
        #region SaveUser
        [Test]
        public void SaveUserExistingByWwid()
        {
            var repo = Dependencies.GetInstance<MembershipRepository>();
            var user = UserMocks.GetUser(1402);
            user.Username = "updated username";
            user.Email = "updated email";
            user.BuildSystemLogin = "updated login";
            user.CostCenter = "updated cost center";
            user.BusinessGroup = "updated business group";
            user.BusinessUnit = "updated business unit";
            var actual = repo.SaveUser(user);
            JsonAssert.AreEqual(user.Id, actual.Id);
            JsonAssert.AreEqual(user.Username, actual.Username);
            JsonAssert.AreEqual(user.Email, actual.Email);
            JsonAssert.AreEqual(user.BuildSystemLogin, actual.BuildSystemLogin);
            JsonAssert.AreEqual(user.CostCenter, actual.CostCenter);
            JsonAssert.AreEqual(user.BusinessGroup, actual.BusinessGroup);
            JsonAssert.AreEqual(user.BusinessUnit, actual.BusinessUnit);
            JsonAssert.AreEqual(new DateTime(2000, 1, 1, 0, 0, 0, DateTimeKind.Utc), actual.LastLogin);
        }

        [Test]
        public void SaveUserExistingByUsername()
        {
            var repo = Dependencies.GetInstance<MembershipRepository>();
            var user = UserMocks.GetUser(1402);
            user.Wwid = "updated wwid";
            user.Email = "updated email";
            user.BuildSystemLogin = "updated login";
            user.CostCenter = "updated cost center";
            user.BusinessGroup = "updated business group";
            user.BusinessUnit = "updated business unit";
            var actual = repo.SaveUser(user);
            JsonAssert.AreEqual(user.Id, actual.Id);
            JsonAssert.AreEqual(user.Username, actual.Username);
            JsonAssert.AreEqual(user.Email, actual.Email);
            JsonAssert.AreEqual(user.BuildSystemLogin, actual.BuildSystemLogin);
            JsonAssert.AreEqual(user.CostCenter, actual.CostCenter);
            JsonAssert.AreEqual(user.BusinessGroup, actual.BusinessGroup);
            JsonAssert.AreEqual(user.BusinessUnit, actual.BusinessUnit);
            JsonAssert.AreEqual(new DateTime(2000, 1, 1, 0, 0, 0, DateTimeKind.Utc), actual.LastLogin);
        }

        [Test]
        public void SaveNewUser()
        {
            var repo = Dependencies.GetInstance<MembershipRepository>();
            var user = UserMocks.GetUser(0);
            var actual = repo.SaveUser(user);
            JsonAssert.AreEqual(1404, actual.Id);
            JsonAssert.AreEqual(user.Username, actual.Username);
            JsonAssert.AreEqual(user.Email, actual.Email);
            JsonAssert.AreEqual(user.BuildSystemLogin, actual.BuildSystemLogin);
            JsonAssert.AreEqual(user.CostCenter, actual.CostCenter);
            JsonAssert.AreEqual(user.BusinessGroup, actual.BusinessGroup);
            JsonAssert.AreEqual(user.BusinessUnit, actual.BusinessUnit);
            JsonAssert.AreEqual(new DateTime(1999, 1, 1, 0, 0, 0, DateTimeKind.Utc), actual.LastLogin);
        }
        #endregion

        #region GetUser

        [Test]
        public void GetUserByNameSuccess()
        {
            var repo = Dependencies.GetInstance<MembershipRepository>();
            var user = repo.GetUser("Test user name 1401");
            Assert.AreEqual(1401, user.Id);
        }

        [Test]
        public void GetUserByName()
        {
            var repo = Dependencies.GetInstance<MembershipRepository>();
            var user = repo.GetUser("invalid");
            Assert.IsNull(user);
        }

        [Test]
        public void GetUserByIdSuccess()
        {
            var repo = Dependencies.GetInstance<MembershipRepository>();
            var user = repo.GetUser(1401);
            Assert.AreEqual(1401, user.Id);
        }

        [Test]
        public void GetUserById()
        {
            var repo = Dependencies.GetInstance<MembershipRepository>();
            var user = repo.GetUser(0);
            Assert.IsNull(user);
        }

        #endregion

        #region GetProductGroups

        [Test]
        public void GetProductGroups()
        {
            var repo = Dependencies.GetInstance<MembershipRepository>();
            var actual = repo.GetProductGroupCounts();
            Assert.AreEqual(3, actual.Count());
            Assert.AreEqual(new int[] { 2101, 2102, 2103 }, actual.Select(a => a.Group.Id).ToList());
            Assert.AreEqual(new int[] { 2, 1, 1 }, actual.Select(a => a.Permissions).ToList());
        }

        #endregion

        #region GetGroups

        [Test]
        public void GetGroups()
        {
            var repo = Dependencies.GetInstance<MembershipRepository>();
            var actual = repo.GetGroupCounts();
            Assert.AreEqual(3, actual.Count());
            Assert.AreEqual(new int[] { 2001, 2002, 2003 }, actual.Select(a => a.Group.Id).ToList());
            Assert.AreEqual(new int[] { 1, 2, 1 }, actual.Select(a => a.Users).ToList());
            Assert.AreEqual(new int[] { 2, 1, 1 }, actual.Select(a => a.Permissions).ToList());
        }

        #endregion
    }
}
