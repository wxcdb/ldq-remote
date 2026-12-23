package com.ldq.rdp.ui.home

import com.ldq.rdp.model.ConnectionProfile
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 「更多设置」里的麦克风/摄像头开关属于连接期能力，必须能穿过编辑表单落回档案，
 * 否则用户打开后一保存就丢，表现成「开关怎么都记不住」。
 */
class ProfileEditorRedirectTest {

  private fun newForm(): ProfileEditorFormState = ProfileEditorFormState(
    initial = ConnectionProfile(name = "办公室", host = "192.168.1.10"),
    relayPool = emptyList(),
    defaultRelayIds = emptyList(),
  )

  @Test
  fun micAndCameraRedirectionSurviveSave() {
    val form = newForm()
    assertFalse(form.buildSavedProfile().redirectMicrophone)
    assertFalse(form.buildSavedProfile().redirectCamera)

    form.redirectMicrophone = true
    form.redirectCamera = true

    val saved = form.buildSavedProfile()
    assertTrue("麦克风重定向应在保存后保留", saved.redirectMicrophone)
    assertTrue("摄像头重定向应在保存后保留", saved.redirectCamera)
  }

  @Test
  fun redirectionFieldsSeedFromExistingProfile() {
    val initial = ConnectionProfile(
      name = "客厅",
      host = "10.0.0.8",
      redirectMicrophone = true,
      redirectCamera = true,
    )
    val form = ProfileEditorFormState(initial, emptyList(), emptyList())
    assertTrue(form.redirectMicrophone)
    assertTrue(form.redirectCamera)
  }
}
