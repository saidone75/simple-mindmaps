/*
 * Alice's Simple Mind Maps
 * Copyright (C) 2026 Miss Alice & Saidone
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package org.saidone.mindmaps.i18n;

import jakarta.servlet.http.HttpServletRequest;
import lombok.val;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.util.UriComponentsBuilder;

@ControllerAdvice(assignableTypes = {
        org.saidone.mindmaps.controller.LoginPageController.class,
        org.saidone.mindmaps.controller.MindMapPageController.class,
        org.saidone.mindmaps.controller.UserPreferencesController.class,
        org.saidone.mindmaps.controller.MapGameController.class,
        org.saidone.mindmaps.controller.TeacherGamesController.class
})
public class I18nModelAdvice {
    @ModelAttribute
    public void messages(Model model, HttpServletRequest request) {
        model.addAttribute("clientMessages", Messages.clientMessages());
        model.addAttribute("interfaceLanguage", Messages.locale().getLanguage());
        model.addAttribute("interfaceDirection", "ar".equals(Messages.locale().getLanguage()) ? "rtl" : "ltr");
        val uri = UriComponentsBuilder.fromPath(request.getRequestURI()).query(request.getQueryString());
        model.addAttribute("italianLanguageUrl", uri.cloneBuilder().replaceQueryParam("lang", "it").build(true).toUriString());
        model.addAttribute("arabicLanguageUrl", uri.cloneBuilder().replaceQueryParam("lang", "ar").build(true).toUriString());
        model.addAttribute("englishLanguageUrl", uri.cloneBuilder().replaceQueryParam("lang", "en").build(true).toUriString());
    }
}
